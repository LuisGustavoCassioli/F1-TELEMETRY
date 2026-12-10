import { PRIORITY_WEIGHTS } from './voiceMessages';
import { EngineerEventPriority, QueuedVoiceMessage } from './voiceTypes';

export interface VoiceQueueOptions {
  maxSize?: number;
  defaultTtlMs?: number;
  nowProvider?: () => number;
}

export interface EnqueueResult {
  added: boolean;
  expired: QueuedVoiceMessage[];
  dropped: QueuedVoiceMessage[];
}

/**
 * Voice Engineer 2.0 — Strict, bounded priority queue (default max 3 pending messages).
 * Prevents backlog buildup, drops stale messages by TTL, deduplicates, and reports dropped/expired items.
 */
export class VoiceQueue {
  private items: QueuedVoiceMessage[] = [];
  private readonly maxSize: number;
  private readonly defaultTtlMs: number;
  private readonly nowProvider: () => number;

  constructor(options: VoiceQueueOptions = {}) {
    this.maxSize = options.maxSize ?? 3;
    this.defaultTtlMs = options.defaultTtlMs ?? 8_000;
    this.nowProvider = options.nowProvider ?? (() => Date.now());
  }

  public enqueue(
    msg: Omit<QueuedVoiceMessage, 'enqueuedAt' | 'expiresAt'> & { ttlMs?: number }
  ): EnqueueResult {
    const now = this.nowProvider();
    const expired = this.pruneExpired(now);

    // Prevent duplicate eventKey or identical message already waiting in queue
    const duplicate = this.items.some(
      (existing) =>
        existing.eventKey === msg.eventKey || existing.message === msg.message
    );
    if (duplicate) {
      return { added: false, expired, dropped: [] };
    }

    const ttlMs = msg.ttlMs ?? this.getTtlForPriority(msg.priority);
    const queued: QueuedVoiceMessage = {
      id: msg.id,
      eventKey: msg.eventKey,
      category: msg.category,
      priority: msg.priority,
      message: msg.message,
      enqueuedAt: now,
      expiresAt: now + ttlMs,
    };

    // Insert sorted by descending priority weight (FIFO within same priority)
    const weight = PRIORITY_WEIGHTS[queued.priority];
    let insertIdx = this.items.length;
    for (let i = 0; i < this.items.length; i++) {
      if (weight > PRIORITY_WEIGHTS[this.items[i].priority]) {
        insertIdx = i;
        break;
      }
    }
    this.items.splice(insertIdx, 0, queued);

    // Enforce strict max queue size by dropping lowest-priority oldest messages at the tail
    const dropped: QueuedVoiceMessage[] = [];
    while (this.items.length > this.maxSize) {
      const removed = this.items.pop();
      if (removed) {
        dropped.push(removed);
      }
    }

    const wasAdded = this.items.some((item) => item.id === queued.id);
    return { added: wasAdded, expired, dropped };
  }

  public dequeue(): { item: QueuedVoiceMessage | null; expired: QueuedVoiceMessage[] } {
    const expired = this.pruneExpired(this.nowProvider());
    return { item: this.items.shift() ?? null, expired };
  }

  public peek(): QueuedVoiceMessage | null {
    this.pruneExpired(this.nowProvider());
    return this.items[0] ?? null;
  }

  public pruneExpired(now = this.nowProvider()): QueuedVoiceMessage[] {
    const expired: QueuedVoiceMessage[] = [];
    const remaining: QueuedVoiceMessage[] = [];
    for (const item of this.items) {
      if (item.expiresAt <= now) {
        expired.push(item);
      } else {
        remaining.push(item);
      }
    }
    this.items = remaining;
    return expired;
  }

  public cancelLowerThan(priority: EngineerEventPriority): QueuedVoiceMessage[] {
    const minWeight = PRIORITY_WEIGHTS[priority];
    const cancelled: QueuedVoiceMessage[] = [];
    const remaining: QueuedVoiceMessage[] = [];
    for (const item of this.items) {
      if (PRIORITY_WEIGHTS[item.priority] < minWeight) {
        cancelled.push(item);
      } else {
        remaining.push(item);
      }
    }
    this.items = remaining;
    return cancelled;
  }

  public clear(): QueuedVoiceMessage[] {
    const cancelled = [...this.items];
    this.items = [];
    return cancelled;
  }

  public size(): number {
    this.pruneExpired(this.nowProvider());
    return this.items.length;
  }

  public getAll(): QueuedVoiceMessage[] {
    this.pruneExpired(this.nowProvider());
    return [...this.items];
  }

  private getTtlForPriority(priority: EngineerEventPriority): number {
    switch (priority) {
      case 'CRITICAL':
        return 18_000;
      case 'HIGH':
        return 12_000;
      case 'MEDIUM':
        return this.defaultTtlMs;
      case 'LOW':
        return 5_000;
    }
  }
}
