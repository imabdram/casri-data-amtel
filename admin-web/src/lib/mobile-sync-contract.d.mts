export interface CustomerSyncEvent {
  eventId: string;
  entityId: string;
  entityType: "customer" | "transaction" | "unknown_payment" | "external_recharge" | "ignored_number" | "amtel_sales_event";
  operation: "upsert" | "delete";
  entityVersion: number;
  payload: Record<string, unknown> | null;
}

export interface CustomerSyncRequest {
  deviceId: string;
  cursor: number;
  events: CustomerSyncEvent[];
}

export interface SyncTransaction {
  findActiveDevice(accountId: string, deviceId: string): Promise<{ id: string } | null>;
  insertEventIfAbsent(accountId: string, deviceId: string, event: CustomerSyncEvent): Promise<void>;
  listEventsAfter(accountId: string, cursor: number, limit: number): Promise<Array<{ sequence: number | string } & Record<string, unknown>>>;
  touchDevice(deviceId: string, accountId: string, cursor: number): Promise<void>;
}

export interface SyncStore {
  transaction<T>(work: (tx: SyncTransaction) => Promise<T>): Promise<T>;
}

export class MobileSyncDeviceError extends Error {}
export class MobileSyncDeviceRevokedError extends Error {}

export const MAX_SYNC_UPLOAD_EVENTS: number;
export const MAX_SYNC_RETURN_EVENTS: number;
export const MAX_SYNC_EVENT_PAYLOAD_BYTES: number;
export function validateSyncRequest(value: unknown):
  | { ok: true; data: CustomerSyncRequest }
  | { ok: false; code: "invalid_request" | "invalid_event"; error: string };
export function processCustomerSync(
  accountId: string,
  request: CustomerSyncRequest,
  store: SyncStore
): Promise<{ events: Array<{ sequence: number | string } & Record<string, unknown>>; cursor: number }>;
