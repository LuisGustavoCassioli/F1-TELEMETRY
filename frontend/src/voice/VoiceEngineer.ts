import { PRIORITY_WEIGHTS, VOICE_TEST_MESSAGES } from './voiceMessages';
import { VoiceQueue } from './VoiceQueue';
import { DEFAULT_VOICE_SETTINGS } from './VoiceSettings';
import {
  AvailableVoiceInfo,
  EngineerEventDto,
  EngineerEventPriority,
  QueuedVoiceMessage,
  SpeechEngineState,
  VoiceSynthesisConfig,
} from './voiceTypes';

export interface VoiceEngineerSnapshot {
  supported: boolean;
  audioUnlocked: boolean;
  state: SpeechEngineState;
  hasPtBrVoice: boolean;
  availableVoices: AvailableVoiceInfo[];
  activeVoiceName: string | null;
  currentSpeaking: QueuedVoiceMessage | null;
  nextInQueue: QueuedVoiceMessage | null;
  queueSize: number;
  lastError: string | null;
}

export type SpeechOutcome =
  | 'SPOKEN'
  | 'INTERRUPTED'
  | 'EXPIRED'
  | 'CANCELLED'
  | 'ERROR';

type StateListener = (snapshot: VoiceEngineerSnapshot) => void;
type SpeechOutcomeListener = (
  message: QueuedVoiceMessage,
  outcome: SpeechOutcome
) => void;

export interface VoiceEngineerDeps {
  speechSynthesis?: SpeechSynthesis | null;
  utteranceFactory?: (text: string) => SpeechSynthesisUtterance;
  nowProvider?: () => number;
  queue?: VoiceQueue;
  watchdogTimeoutMs?: number;
}

/**
 * Voice Engineer 2.0 — Local Web Speech API controller.
 *
 * Improvements in 2.0:
 * - Strict bounded queue (max 3 pending messages) with TTL expiration reporting.
 * - LOW priority messages never accumulate when engineer is busy.
 * - Automatic queue cancellation on session end, game disconnect, or WebSocket disconnect.
 * - Never replays stale messages after a CRITICAL interruption.
 * - Watchdog timer prevents browser speechSynthesis background deadlocks.
 */
export class VoiceEngineer {
  private readonly synth: SpeechSynthesis | null;
  private readonly utteranceFactory: (text: string) => SpeechSynthesisUtterance;
  private readonly nowProvider: () => number;
  private readonly queue: VoiceQueue;
  private readonly watchdogTimeoutMs: number;

  private config: VoiceSynthesisConfig = { ...DEFAULT_VOICE_SETTINGS };
  private rawVoices: SpeechSynthesisVoice[] = [];
  private availableVoices: AvailableVoiceInfo[] = [];
  private hasPtBrVoice = false;

  private audioUnlocked = false;
  private state: SpeechEngineState = 'LOCKED';
  private currentSpeaking: QueuedVoiceMessage | null = null;
  private lastError: string | null = null;
  private watchdogTimer: ReturnType<typeof setTimeout> | null = null;

  private readonly recentEventTimestamps = new Map<string, number>();
  private readonly stateListeners = new Set<StateListener>();
  private readonly outcomeListeners = new Set<SpeechOutcomeListener>();

  private boundVoicesChanged: (() => void) | null = null;

  constructor(deps: VoiceEngineerDeps = {}) {
    this.nowProvider = deps.nowProvider ?? (() => Date.now());
    this.queue = deps.queue ?? new VoiceQueue({ maxSize: 3, nowProvider: this.nowProvider });
    this.watchdogTimeoutMs = deps.watchdogTimeoutMs ?? 12_000;

    if (deps.speechSynthesis !== undefined) {
      this.synth = deps.speechSynthesis;
    } else if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      this.synth = window.speechSynthesis;
    } else {
      this.synth = null;
    }

    this.utteranceFactory =
      deps.utteranceFactory ?? ((text: string) => new SpeechSynthesisUtterance(text));

    if (!this.synth) {
      this.state = 'UNSUPPORTED';
    } else {
      this.refreshVoices();
      this.boundVoicesChanged = () => this.refreshVoices();
      if (typeof this.synth.addEventListener === 'function') {
        this.synth.addEventListener('voiceschanged', this.boundVoicesChanged);
      } else {
        this.synth.onvoiceschanged = this.boundVoicesChanged;
      }
    }
  }

  public isSupported(): boolean {
    return this.synth !== null;
  }

  public refreshVoices(): AvailableVoiceInfo[] {
    if (!this.synth) {
      this.rawVoices = [];
      this.availableVoices = [];
      this.hasPtBrVoice = false;
      this.notifyState();
      return [];
    }

    try {
      const voices = this.synth.getVoices() ?? [];
      this.rawVoices = voices;
      this.availableVoices = voices.map((v) => ({
        voiceURI: v.voiceURI,
        name: v.name,
        lang: v.lang,
        localService: v.localService,
        isPtBr: v.lang.toLowerCase().replace('_', '-').startsWith('pt-br'),
      }));

      this.availableVoices.sort((a, b) => {
        if (a.isPtBr !== b.isPtBr) return a.isPtBr ? -1 : 1;
        const aPt = a.lang.toLowerCase().startsWith('pt');
        const bPt = b.lang.toLowerCase().startsWith('pt');
        if (aPt !== bPt) return aPt ? -1 : 1;
        return a.name.localeCompare(b.name);
      });

      this.hasPtBrVoice = this.availableVoices.some((v) => v.isPtBr);
      this.notifyState();
      return this.availableVoices;
    } catch {
      this.lastError = 'Falha ao consultar vozes instaladas no navegador.';
      this.notifyState();
      return [];
    }
  }

  public updateConfig(nextConfig: VoiceSynthesisConfig): void {
    this.config = { ...nextConfig };
    if (!this.synth) {
      this.state = 'UNSUPPORTED';
      this.notifyState();
      return;
    }

    if (!this.config.enabled || this.config.muted || this.config.profile === 'SILENT') {
      this.cancelAll();
      this.state = this.audioUnlocked ? 'MUTED' : 'LOCKED';
    } else if (this.audioUnlocked && this.state === 'MUTED') {
      this.state = 'IDLE';
    }
    this.notifyState();
  }

  public unlockAudio(speakConfirmation = false): boolean {
    if (!this.synth) {
      this.state = 'UNSUPPORTED';
      this.notifyState();
      return false;
    }

    this.audioUnlocked = true;
    this.lastError = null;
    this.state =
      !this.config.enabled || this.config.muted || this.config.profile === 'SILENT'
        ? 'MUTED'
        : 'IDLE';
    this.notifyState();

    if (speakConfirmation && this.state === 'IDLE') {
      this.speakTestMessage(VOICE_TEST_MESSAGES.voiceActivated);
    } else {
      this.processNext();
    }
    return true;
  }

  public enqueueEvent(event: EngineerEventDto): 'QUEUED' | 'SUPPRESSED' {
    if (!this.synth) {
      return 'SUPPRESSED';
    }

    // Do not accumulate queued messages while audio is still locked
    if (!this.audioUnlocked) {
      return 'SUPPRESSED';
    }

    if (
      !this.config.enabled ||
      this.config.muted ||
      this.config.profile === 'SILENT'
    ) {
      return 'SUPPRESSED';
    }

    if (this.config.enabledCategories && this.config.enabledCategories[event.category] === false) {
      return 'SUPPRESSED';
    }

    if (
      this.config.profile === 'ALERTS_ONLY' &&
      PRIORITY_WEIGHTS[event.priority] < PRIORITY_WEIGHTS.HIGH
    ) {
      return 'SUPPRESSED';
    }

    if (
      (this.config.profile === 'REDUCED' || this.config.profile === 'RACE_MODE') &&
      event.priority === 'LOW'
    ) {
      return 'SUPPRESSED';
    }

    // LOW priority messages must NEVER accumulate when the engineer is already speaking or busy
    if (event.priority === 'LOW' && (this.currentSpeaking !== null || this.queue.size() > 0)) {
      return 'SUPPRESSED';
    }

    // Session ended: cancel stale queued items before voicing session end
    if (event.eventKey === 'session.ended') {
      this.cancelPendingQueueOnly();
    }

    // Client-side cooldown safeguard
    const now = this.nowProvider();
    const minCooldownMs = Math.max(event.cooldownSeconds, this.config.cooldownSeconds) * 1000;
    const lastSpokenAt = this.recentEventTimestamps.get(event.eventKey);
    if (
      event.eventKey !== 'system.radio_check' &&
      event.priority !== 'CRITICAL' &&
      lastSpokenAt !== undefined &&
      now - lastSpokenAt < minCooldownMs
    ) {
      return 'SUPPRESSED';
    }

    // Never duplicate currently speaking message
    if (
      this.currentSpeaking &&
      (this.currentSpeaking.eventKey === event.eventKey ||
        this.currentSpeaking.message === event.message)
    ) {
      return 'SUPPRESSED';
    }

    // Interruption rule: CRITICAL interrupts lower-priority active speech AND clears all lower-priority queued items
    // so stale messages are never replayed after an interruption.
    if (
      event.priority === 'CRITICAL' &&
      this.currentSpeaking &&
      PRIORITY_WEIGHTS[this.currentSpeaking.priority] < PRIORITY_WEIGHTS.CRITICAL
    ) {
      const interrupted = this.currentSpeaking;
      this.currentSpeaking = null;
      this.clearWatchdog();
      const cancelledQueued = this.queue.cancelLowerThan('CRITICAL');
      cancelledQueued.forEach((m) => this.notifyOutcome(m, 'CANCELLED'));
      this.synth.cancel();
      this.notifyOutcome(interrupted, 'INTERRUPTED');
    }

    const result = this.queue.enqueue({
      id: event.id,
      eventKey: event.eventKey,
      category: event.category,
      priority: event.priority,
      message: event.message,
    });

    result.expired.forEach((m) => this.notifyOutcome(m, 'EXPIRED'));
    result.dropped.forEach((m) => this.notifyOutcome(m, 'CANCELLED'));

    if (!result.added) {
      return 'SUPPRESSED';
    }

    this.recentEventTimestamps.set(event.eventKey, now);
    this.pruneRecentTimestamps(now);
    this.notifyState();

    this.processNext();
    return 'QUEUED';
  }

  public onGameDisconnected(): void {
    this.cancelAll();
  }

  public onSessionEnded(): void {
    this.cancelPendingQueueOnly();
  }

  public speakTestMessage(text: string = VOICE_TEST_MESSAGES.radioCheck): boolean {
    if (!this.synth) {
      this.lastError = VOICE_TEST_MESSAGES.unsupportedBrowser;
      this.state = 'UNSUPPORTED';
      this.notifyState();
      return false;
    }

    this.audioUnlocked = true;
    this.lastError = null;
    this.cancelAll();

    const testMsg: QueuedVoiceMessage = {
      id: `test-${this.nowProvider()}`,
      eventKey: 'system.radio_check',
      category: 'SESSION',
      priority: 'HIGH',
      message: text,
      enqueuedAt: this.nowProvider(),
      expiresAt: this.nowProvider() + 15_000,
    };

    this.speakNow(testMsg);
    return true;
  }

  public cancelPendingQueueOnly(): void {
    const cancelled = this.queue.clear();
    cancelled.forEach((m) => this.notifyOutcome(m, 'CANCELLED'));
    this.notifyState();
  }

  public cancelAll(): void {
    this.clearWatchdog();
    const cancelled = this.queue.clear();
    cancelled.forEach((m) => this.notifyOutcome(m, 'CANCELLED'));

    if (this.currentSpeaking) {
      const interrupted = this.currentSpeaking;
      this.currentSpeaking = null;
      this.notifyOutcome(interrupted, 'INTERRUPTED');
    }
    if (this.synth) {
      try {
        this.synth.cancel();
      } catch {
        // Ignore browser speech cancel error
      }
    }
    if (this.synth && this.audioUnlocked) {
      this.state =
        !this.config.enabled || this.config.muted || this.config.profile === 'SILENT'
          ? 'MUTED'
          : 'IDLE';
    }
    this.notifyState();
  }

  public getSnapshot(): VoiceEngineerSnapshot {
    const selectedVoice = this.resolveVoice();
    return {
      supported: this.isSupported(),
      audioUnlocked: this.audioUnlocked,
      state: this.state,
      hasPtBrVoice: this.hasPtBrVoice,
      availableVoices: this.availableVoices,
      activeVoiceName: selectedVoice ? `${selectedVoice.name} (${selectedVoice.lang})` : null,
      currentSpeaking: this.currentSpeaking,
      nextInQueue: this.queue.peek(),
      queueSize: this.queue.size(),
      lastError: this.lastError,
    };
  }

  public subscribeState(listener: StateListener): () => void {
    this.stateListeners.add(listener);
    listener(this.getSnapshot());
    return () => {
      this.stateListeners.delete(listener);
    };
  }

  public subscribeOutcome(listener: SpeechOutcomeListener): () => void {
    this.outcomeListeners.add(listener);
    return () => {
      this.outcomeListeners.delete(listener);
    };
  }

  public destroy(): void {
    this.cancelAll();
    if (this.synth && this.boundVoicesChanged) {
      if (typeof this.synth.removeEventListener === 'function') {
        this.synth.removeEventListener('voiceschanged', this.boundVoicesChanged);
      } else if (this.synth.onvoiceschanged === this.boundVoicesChanged) {
        this.synth.onvoiceschanged = null;
      }
    }
    this.stateListeners.clear();
    this.outcomeListeners.clear();
  }

  private processNext(): void {
    if (!this.synth || !this.audioUnlocked || this.currentSpeaking) {
      return;
    }
    if (!this.config.enabled || this.config.muted || this.config.profile === 'SILENT') {
      return;
    }

    const { item, expired } = this.queue.dequeue();
    expired.forEach((m) => this.notifyOutcome(m, 'EXPIRED'));

    if (!item) {
      this.state = 'IDLE';
      this.notifyState();
      return;
    }

    this.speakNow(item);
  }

  private speakNow(msg: QueuedVoiceMessage): void {
    if (!this.synth) return;

    try {
      const utterance = this.utteranceFactory(msg.message);
      const chosenVoice = this.resolveVoice();
      if (chosenVoice) {
        utterance.voice = chosenVoice;
        utterance.lang = chosenVoice.lang;
      } else {
        utterance.lang = this.config.lang || 'pt-BR';
      }

      utterance.rate = this.config.rate;
      utterance.pitch = this.config.pitch;
      utterance.volume = this.config.volume;

      this.currentSpeaking = msg;
      this.state = 'SPEAKING';
      this.lastError = null;
      this.notifyState();

      // Watchdog prevents silent Chrome/Edge background synthesis stall from freezing the queue
      this.clearWatchdog();
      this.watchdogTimer = setTimeout(() => {
        if (this.currentSpeaking?.id === msg.id) {
          this.currentSpeaking = null;
          try {
            this.synth?.cancel();
          } catch {
            // ignore
          }
          this.notifyOutcome(msg, 'EXPIRED');
          this.state = 'IDLE';
          this.notifyState();
          this.processNext();
        }
      }, this.watchdogTimeoutMs);

      utterance.onend = () => {
        if (this.currentSpeaking?.id === msg.id) {
          this.clearWatchdog();
          this.currentSpeaking = null;
          this.notifyOutcome(msg, 'SPOKEN');
          this.state =
            !this.config.enabled || this.config.muted || this.config.profile === 'SILENT'
              ? 'MUTED'
              : 'IDLE';
          this.notifyState();
          this.processNext();
        }
      };

      utterance.onerror = (event: SpeechSynthesisErrorEvent) => {
        if (this.currentSpeaking?.id === msg.id) {
          this.clearWatchdog();
          this.currentSpeaking = null;
          const errCode = event?.error ?? 'unknown';
          if (errCode !== 'canceled' && errCode !== 'interrupted') {
            this.lastError = `Erro na síntese de voz: ${errCode}`;
            this.state = 'ERROR';
            this.notifyOutcome(msg, 'ERROR');
          } else {
            this.state = 'IDLE';
          }
          this.notifyState();
          this.processNext();
        }
      };

      this.synth.speak(utterance);
    } catch {
      this.clearWatchdog();
      this.currentSpeaking = null;
      this.lastError = 'Falha ao iniciar síntese de voz no navegador.';
      this.state = 'ERROR';
      this.notifyOutcome(msg, 'ERROR');
      this.notifyState();
    }
  }

  private clearWatchdog(): void {
    if (this.watchdogTimer !== null) {
      clearTimeout(this.watchdogTimer);
      this.watchdogTimer = null;
    }
  }

  private resolveVoice(): SpeechSynthesisVoice | null {
    if (this.rawVoices.length === 0) {
      return null;
    }
    if (this.config.voiceURI) {
      const manual = this.rawVoices.find((v) => v.voiceURI === this.config.voiceURI);
      if (manual) return manual;
    }
    const ptBr = this.rawVoices.find((v) =>
      v.lang.toLowerCase().replace('_', '-').startsWith('pt-br')
    );
    if (ptBr) return ptBr;

    const anyPt = this.rawVoices.find((v) => v.lang.toLowerCase().startsWith('pt'));
    if (anyPt) return anyPt;

    return this.rawVoices[0] ?? null;
  }

  private pruneRecentTimestamps(now: number): void {
    if (this.recentEventTimestamps.size <= 100) return;
    const cutoff = now - 300_000;
    for (const [key, ts] of this.recentEventTimestamps.entries()) {
      if (ts < cutoff) {
        this.recentEventTimestamps.delete(key);
      }
    }
  }

  private notifyState(): void {
    const snap = this.getSnapshot();
    for (const listener of this.stateListeners) {
      listener(snap);
    }
  }

  private notifyOutcome(msg: QueuedVoiceMessage, outcome: SpeechOutcome): void {
    for (const listener of this.outcomeListeners) {
      listener(msg, outcome);
    }
  }
}

export function shouldInterrupt(
  incoming: EngineerEventPriority,
  current: EngineerEventPriority
): boolean {
  return (
    incoming === 'CRITICAL' &&
    PRIORITY_WEIGHTS[incoming] > PRIORITY_WEIGHTS[current]
  );
}
