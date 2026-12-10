import { describe, expect, it, vi } from 'vitest';
import { VoiceQueue } from '../VoiceQueue';
import { VoiceEngineer, SpeechOutcome } from '../VoiceEngineer';
import { clampVoiceSettings, DEFAULT_VOICE_SETTINGS } from '../VoiceSettings';
import { EngineerEventDto } from '../voiceTypes';

interface MockUtterance {
  text: string;
  lang: string;
  rate: number;
  pitch: number;
  volume: number;
  voice: SpeechSynthesisVoice | null;
  onend: (() => void) | null;
  onerror: ((e: { error: string }) => void) | null;
}

function createMockSpeechEnv(voices: Partial<SpeechSynthesisVoice>[] = []) {
  const spoken: MockUtterance[] = [];
  const cancelSpy = vi.fn();

  const mockSynth = {
    getVoices: vi.fn(() => voices as SpeechSynthesisVoice[]),
    speak: vi.fn((u: MockUtterance) => {
      spoken.push(u);
    }),
    cancel: cancelSpy,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
  } as unknown as SpeechSynthesis;

  const utteranceFactory = (text: string) =>
    ({
      text,
      lang: 'pt-BR',
      rate: 1.0,
      pitch: 0.95,
      volume: 0.85,
      voice: null,
      onend: null,
      onerror: null,
    }) as unknown as SpeechSynthesisUtterance;

  return { mockSynth, spoken, cancelSpy, utteranceFactory };
}

function makeTestEvent(overrides: Partial<EngineerEventDto> = {}): EngineerEventDto {
  return {
    id: `evt-${Math.random().toString(36).slice(2)}`,
    eventKey: 'laps.personal_best',
    category: 'LAPS',
    priority: 'MEDIUM',
    message: 'Boa volta. Novo recorde pessoal.',
    timestamp: new Date().toISOString(),
    cooldownSeconds: 10,
    triggerCondition: 'Test fixture',
    ...overrides,
  };
}

describe('VoiceQueue 2.0 (Strict Bounded Priority Queue)', () => {
  it('orders messages by priority CRITICAL > HIGH > MEDIUM and enforces maxSize=3', () => {
    let now = 1000;
    const queue = new VoiceQueue({ maxSize: 3, nowProvider: () => now });

    queue.enqueue({ id: '1', eventKey: 'low', category: 'TELEMETRY', priority: 'LOW', message: 'Baixa' });
    queue.enqueue({ id: '2', eventKey: 'med', category: 'LAPS', priority: 'MEDIUM', message: 'Media' });
    queue.enqueue({ id: '3', eventKey: 'crit', category: 'ENGINE', priority: 'CRITICAL', message: 'Critica' });
    const res = queue.enqueue({ id: '4', eventKey: 'high', category: 'TYRES', priority: 'HIGH', message: 'Alta' });

    // Max size 3 drops LOW item
    expect(res.added).toBe(true);
    expect(res.dropped.length).toBe(1);
    expect(res.dropped[0].priority).toBe('LOW');

    expect(queue.dequeue().item?.priority).toBe('CRITICAL');
    expect(queue.dequeue().item?.priority).toBe('HIGH');
    expect(queue.dequeue().item?.priority).toBe('MEDIUM');
  });

  it('prevents duplicate eventKey or duplicate message in queue', () => {
    const queue = new VoiceQueue();
    const first = queue.enqueue({ id: '1', eventKey: 'tyres.high', category: 'TYRES', priority: 'HIGH', message: 'Pneu quente' });
    const dupKey = queue.enqueue({ id: '2', eventKey: 'tyres.high', category: 'TYRES', priority: 'HIGH', message: 'Outra frase' });
    const dupMsg = queue.enqueue({ id: '3', eventKey: 'other', category: 'TYRES', priority: 'HIGH', message: 'Pneu quente' });

    expect(first.added).toBe(true);
    expect(dupKey.added).toBe(false);
    expect(dupMsg.added).toBe(false);
    expect(queue.size()).toBe(1);
  });

  it('expires stale messages past TTL and returns expired items for status tracking', () => {
    let now = 1000;
    const queue = new VoiceQueue({ maxSize: 3, defaultTtlMs: 5000, nowProvider: () => now });

    queue.enqueue({ id: '1', eventKey: 'a', category: 'LAPS', priority: 'MEDIUM', message: 'A', ttlMs: 3000 });
    queue.enqueue({ id: '2', eventKey: 'b', category: 'TYRES', priority: 'HIGH', message: 'B', ttlMs: 8000 });

    now += 4000;
    const { item, expired } = queue.dequeue();
    expect(expired.length).toBe(1);
    expect(expired[0].eventKey).toBe('a');
    expect(item?.eventKey).toBe('b');
  });
});

describe('VoiceEngineer 2.0 (Web Speech API Controller)', () => {
  it('handles unsupported browsers safely without throwing', () => {
    const engineer = new VoiceEngineer({ speechSynthesis: null });
    const snap = engineer.getSnapshot();
    expect(snap.supported).toBe(false);
    expect(snap.state).toBe('UNSUPPORTED');
    expect(engineer.speakTestMessage()).toBe(false);
    expect(engineer.enqueueEvent(makeTestEvent())).toBe('SUPPRESSED');
  });

  it('detects pt-BR voice when available and warns when absent', () => {
    const envWithPtBr = createMockSpeechEnv([
      { name: 'English US', lang: 'en-US', voiceURI: 'en-us', localService: true },
      { name: 'Microsoft Maria', lang: 'pt-BR', voiceURI: 'pt-br-maria', localService: true },
    ]);
    const eng1 = new VoiceEngineer({
      speechSynthesis: envWithPtBr.mockSynth,
      utteranceFactory: envWithPtBr.utteranceFactory,
    });
    expect(eng1.getSnapshot().hasPtBrVoice).toBe(true);
    expect(eng1.getSnapshot().activeVoiceName).toContain('Microsoft Maria');

    const envNoPtBr = createMockSpeechEnv([
      { name: 'English US', lang: 'en-US', voiceURI: 'en-us', localService: true },
    ]);
    const eng2 = new VoiceEngineer({
      speechSynthesis: envNoPtBr.mockSynth,
      utteranceFactory: envNoPtBr.utteranceFactory,
    });
    expect(eng2.getSnapshot().hasPtBrVoice).toBe(false);
  });

  it('prevents LOW priority accumulation while speaking and clears stale queue on CRITICAL interruption', () => {
    let now = 10_000;
    const env = createMockSpeechEnv([
      { name: 'Microsoft Maria', lang: 'pt-BR', voiceURI: 'pt-br-maria', localService: true },
    ]);
    const engineer = new VoiceEngineer({
      speechSynthesis: env.mockSynth,
      utteranceFactory: env.utteranceFactory,
      nowProvider: () => now,
    });
    engineer.updateConfig(clampVoiceSettings({ ...DEFAULT_VOICE_SETTINGS, profile: 'FULL' }));
    engineer.unlockAudio(false);

    const outcomes: { id: string; outcome: SpeechOutcome }[] = [];
    engineer.subscribeOutcome((msg, outcome) => outcomes.push({ id: msg.id, outcome }));

    // Speak MEDIUM event
    engineer.enqueueEvent(makeTestEvent({ id: 'm1', eventKey: 'laps.s1', priority: 'MEDIUM', message: 'Setor um concluído.' }));
    expect(env.spoken.length).toBe(1);

    // Incoming LOW event while busy MUST be suppressed (never accumulates)
    const lowRes = engineer.enqueueEvent(makeTestEvent({ id: 'l1', eventKey: 'laps.loss', priority: 'LOW', message: 'Perda leve.' }));
    expect(lowRes).toBe('SUPPRESSED');
    expect(engineer.getSnapshot().queueSize).toBe(0);

    // Queue a HIGH message while MEDIUM is speaking
    engineer.enqueueEvent(makeTestEvent({ id: 'h1', eventKey: 'tyres.hot', category: 'TYRES', priority: 'HIGH', message: 'Pneu quente.' }));
    expect(engineer.getSnapshot().queueSize).toBe(1);

    // Incoming CRITICAL event interrupts MEDIUM and cancels stale lower-priority queued items
    engineer.enqueueEvent(makeTestEvent({ id: 'c1', eventKey: 'engine.wing_damage', category: 'ENGINE', priority: 'CRITICAL', message: 'Dano na asa dianteira.' }));
    expect(env.cancelSpy).toHaveBeenCalledTimes(1);
    expect(env.spoken[1].text).toBe('Dano na asa dianteira.');
    expect(engineer.getSnapshot().queueSize).toBe(0);
    expect(outcomes.some((o) => o.id === 'm1' && o.outcome === 'INTERRUPTED')).toBe(true);
    expect(outcomes.some((o) => o.id === 'h1' && o.outcome === 'CANCELLED')).toBe(true);
  });

  it('cancels pending queue automatically on session.ended and on game disconnect', () => {
    const env = createMockSpeechEnv([]);
    const engineer = new VoiceEngineer({
      speechSynthesis: env.mockSynth,
      utteranceFactory: env.utteranceFactory,
    });
    engineer.unlockAudio(false);

    // Start speaking one message and enqueue another
    engineer.enqueueEvent(makeTestEvent({ id: 'h1', eventKey: 'tyres.hot', category: 'TYRES', priority: 'HIGH', message: 'Pneu quente.' }));
    engineer.enqueueEvent(makeTestEvent({ id: 'h2', eventKey: 'engine.hot', category: 'ENGINE', priority: 'HIGH', message: 'Motor quente.' }));
    expect(engineer.getSnapshot().queueSize).toBe(1);

    // Session ended cancels pending stale messages in queue
    engineer.enqueueEvent(makeTestEvent({ id: 'end1', eventKey: 'session.ended', category: 'SESSION', priority: 'HIGH', message: 'Sessão encerrada.' }));
    expect(engineer.getSnapshot().nextInQueue?.eventKey).toBe('session.ended');
    expect(engineer.getSnapshot().queueSize).toBe(1);

    // Game disconnect cancels everything immediately
    engineer.onGameDisconnected();
    expect(engineer.getSnapshot().queueSize).toBe(0);
    expect(engineer.getSnapshot().currentSpeaking).toBeNull();
    expect(env.cancelSpy).toHaveBeenCalled();
  });

  it('enforces RACE_MODE profile (blocks LOW) and mute suppression', () => {
    const env = createMockSpeechEnv([]);
    const engineer = new VoiceEngineer({
      speechSynthesis: env.mockSynth,
      utteranceFactory: env.utteranceFactory,
    });
    engineer.updateConfig(clampVoiceSettings({ ...DEFAULT_VOICE_SETTINGS, profile: 'RACE_MODE' }));
    engineer.unlockAudio(false);

    expect(engineer.enqueueEvent(makeTestEvent({ eventKey: 'laps.loss', priority: 'LOW' }))).toBe('SUPPRESSED');
    expect(engineer.enqueueEvent(makeTestEvent({ eventKey: 'safety.yellow', category: 'SAFETY', priority: 'HIGH' }))).toBe('QUEUED');

    // Mute suppresses all
    engineer.updateConfig(clampVoiceSettings({ ...DEFAULT_VOICE_SETTINGS, muted: true }));
    expect(engineer.enqueueEvent(makeTestEvent({ eventKey: 'safety.sc', category: 'SAFETY', priority: 'CRITICAL' }))).toBe('SUPPRESSED');
  });
});
