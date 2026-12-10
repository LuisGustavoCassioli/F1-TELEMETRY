/**
 * Local browser Push-to-Talk Speech Recognition wrapper (Web Speech API).
 * Uses window.SpeechRecognition / webkitSpeechRecognition in pt-BR with zero external APIs or fees.
 */

interface BrowserSpeechRecognitionEvent {
  results: {
    [index: number]: {
      [index: number]: {
        transcript: string;
      };
    };
  };
}

interface BrowserSpeechRecognitionErrorEvent {
  error: string;
}

interface BrowserSpeechRecognition {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  maxAlternatives: number;
  onstart: (() => void) | null;
  onend: (() => void) | null;
  onerror: ((event: BrowserSpeechRecognitionErrorEvent) => void) | null;
  onresult: ((event: BrowserSpeechRecognitionEvent) => void) | null;
  start: () => void;
  stop: () => void;
  abort: () => void;
}

type SpeechRecognitionCtor = new () => BrowserSpeechRecognition;

function getSpeechRecognitionCtor(): SpeechRecognitionCtor | null {
  if (typeof window === 'undefined') return null;
  const w = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

export class WebSpeechRecognizer {
  private recognition: BrowserSpeechRecognition | null = null;
  private listening = false;

  public isSupported(): boolean {
    return getSpeechRecognitionCtor() !== null;
  }

  public isListening(): boolean {
    return this.listening;
  }

  public start(
    onTranscript: (transcript: string) => void,
    onStateChange: (listening: boolean) => void,
    onError: (message: string) => void
  ): void {
    const Ctor = getSpeechRecognitionCtor();
    if (!Ctor) {
      onError('Reconhecimento de voz não suportado neste navegador. Use os botões de Comando Rápido.');
      return;
    }

    this.stop();

    const rec = new Ctor();
    rec.lang = 'pt-BR';
    rec.continuous = false;
    rec.interimResults = false;
    rec.maxAlternatives = 1;

    rec.onstart = () => {
      this.listening = true;
      onStateChange(true);
    };

    rec.onresult = (event) => {
      const text = event.results?.[0]?.[0]?.transcript?.trim() ?? '';
      if (text) {
        onTranscript(text);
      }
    };

    rec.onerror = (event) => {
      this.listening = false;
      onStateChange(false);
      if (event.error === 'not-allowed') {
        onError('Permissão de microfone negada pelo navegador.');
      } else if (event.error === 'no-speech') {
        onError('Nenhuma fala detectada. Tente novamente ou use os Comandos Rápidos.');
      } else if (event.error !== 'aborted') {
        onError(`Erro no reconhecimento de voz: ${event.error}`);
      }
    };

    rec.onend = () => {
      this.listening = false;
      onStateChange(false);
    };

    this.recognition = rec;
    try {
      rec.start();
    } catch {
      this.listening = false;
      onStateChange(false);
      onError('Não foi possível iniciar o microfone.');
    }
  }

  public stop(): void {
    if (this.recognition) {
      try {
        this.recognition.stop();
      } catch {
        // Ignore stop errors if already stopped
      }
      this.recognition = null;
    }
    this.listening = false;
  }
}

export const QUICK_VOICE_COMMANDS: { label: string; transcript: string }[] = [
  { label: 'Resumo Carro', transcript: 'Resumo do carro' },
  { label: 'Temp. Pneus', transcript: 'Temperatura dos pneus' },
  { label: 'Desgaste Pneus', transcript: 'Desgaste dos pneus' },
  { label: 'Combustível', transcript: 'Como está o combustível' },
  { label: 'ERS / Bateria', transcript: 'Como está o ERS' },
  { label: 'Freios', transcript: 'Temperatura dos freios' },
  { label: 'Motor', transcript: 'Temperatura do motor' },
  { label: 'Danos', transcript: 'Tenho algum dano' },
  { label: 'Estratégia / Box', transcript: 'Qual a estratégia de box' },
  { label: 'Posição / Gap', transcript: 'Qual minha posição e diferença' },
  { label: 'Ritmo / Volta', transcript: 'Como está meu ritmo' },
  { label: 'Clima / Pista', transcript: 'Como está o clima e a pista' },
];
