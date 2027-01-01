export const COMMAND_TYPES = {
  SYNC_NOW: "sync_now",
  RESYNC: "resync",
  SET_SETTING: "set_setting",
  CUSTOMER_UPSERT: "customer_upsert",
  UNKNOWN_PAYMENT_RESOLVE: "unknown_payment_resolve",
  QUEUE_RECHARGE: "queue_recharge",
  REVIEW_ACTION: "review_action",
};

export const SAFE_COMMAND_TYPES = new Set([COMMAND_TYPES.SYNC_NOW, COMMAND_TYPES.RESYNC, COMMAND_TYPES.SET_SETTING, COMMAND_TYPES.CUSTOMER_UPSERT, COMMAND_TYPES.UNKNOWN_PAYMENT_RESOLVE]);
export const MONEY_COMMAND_TYPES = new Set([COMMAND_TYPES.QUEUE_RECHARGE, COMMAND_TYPES.REVIEW_ACTION]);
export const ALL_COMMAND_TYPES = new Set([...SAFE_COMMAND_TYPES, ...MONEY_COMMAND_TYPES]);

// The phone only checks for commands on its 15-minute background sync, so commands must
// outlive that interval until a push wake-up exists.
export const MONEY_COMMAND_TTL_MS = 20 * 60 * 1000;
export const SAFE_COMMAND_TTL_MS = 20 * 60 * 1000;

export const ALLOWED_SETTINGS = new Set([
  "master_enabled",
  "review_before_send",
  "sound_enabled",
  "sync_enabled",
]);

export function isUuid(v) {
  return typeof v === "string" && /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(v);
}

export function normalizeCommandType(v) {
  return typeof v === "string" && ALL_COMMAND_TYPES.has(v) ? v : null;
}

export function validateCommandPayload(type, payload) {
  if (!payload || typeof payload !== "object" || Array.isArray(payload)) return { ok: false, error: "Invalid payload." };
  switch (type) {
    case COMMAND_TYPES.SYNC_NOW:
    case COMMAND_TYPES.RESYNC:
      return { ok: true, value: {} };
    case COMMAND_TYPES.SET_SETTING: {
      const key = typeof payload.key === "string" ? payload.key : "";
      if (!ALLOWED_SETTINGS.has(key)) return { ok: false, error: "Setting not allowed." };
      if (typeof payload.value !== "boolean") return { ok: false, error: "Setting value must be boolean." };
      return { ok: true, value: { key, value: payload.value } };
    }
    case COMMAND_TYPES.CUSTOMER_UPSERT: {
      const id = typeof payload.id === "string" && payload.id ? payload.id : null;
      const name = typeof payload.name === "string" ? payload.name.trim() : "";
      const payingNumber = typeof payload.payingNumber === "string" ? payload.payingNumber.trim() : "";
      const rechargeNumber = typeof payload.rechargeNumber === "string" ? payload.rechargeNumber.trim() : "";
      const plan = typeof payload.plan === "string" ? payload.plan : "";
      const isEnabled = typeof payload.isEnabled === "boolean" ? payload.isEnabled : true;
      if (!name || !payingNumber || !rechargeNumber || !plan) return { ok: false, error: "Missing customer fields." };
      if (name.length > 120 || payingNumber.length > 32 || rechargeNumber.length > 32) return { ok: false, error: "Customer fields too long." };
      return { ok: true, value: { id, name, payingNumber, rechargeNumber, plan, isEnabled } };
    }
    case COMMAND_TYPES.UNKNOWN_PAYMENT_RESOLVE: {
      const unknownPaymentId = typeof payload.unknownPaymentId === "string" ? payload.unknownPaymentId : "";
      const action = payload.action === "dismiss" ? "dismiss" : payload.action === "link" ? "link" : "";
      const customerId = typeof payload.customerId === "string" ? payload.customerId : null;
      if (!unknownPaymentId || !action) return { ok: false, error: "Missing unknown payment action." };
      if (action === "link" && !customerId) return { ok: false, error: "Customer required for link." };
      return { ok: true, value: { unknownPaymentId, action, customerId } };
    }
    case COMMAND_TYPES.QUEUE_RECHARGE: {
      const customerId = typeof payload.customerId === "string" ? payload.customerId : "";
      const amount = Number(payload.amount);
      if (!customerId) return { ok: false, error: "Customer is required." };
      if (!Number.isFinite(amount) || amount <= 0 || amount > 100000) return { ok: false, error: "Invalid amount." };
      return { ok: true, value: { customerId, amount } };
    }
    case COMMAND_TYPES.REVIEW_ACTION: {
      const transactionId = typeof payload.transactionId === "string" ? payload.transactionId : "";
      const action = payload.action === "retry" || payload.action === "approve" ? payload.action : "";
      if (!transactionId || !action) return { ok: false, error: "Missing review action." };
      return { ok: true, value: { transactionId, action } };
    }
    default:
      return { ok: false, error: "Unsupported command type." };
  }
}
