export type Operator = {
  id: string;
  username: string;
  email: string;
  status: "invited" | "active" | "suspended";
  passwordChangeRequired: boolean;
  createdAt: string;
  accountId: string;
  activeDevices: number;
};

export type Summary = { accounts: { total: number; active: number }; activeDevices: number };

export type RegisteredDevice = {
  id: string;
  displayName: string;
  appVersion: string;
  amtelSendReady: boolean;
  sahalSmsReady: boolean;
  mycashSmsReady: boolean;
  evcSmsReady: boolean;
  lastSeenAt: string | null;
  revokedAt: string | null;
};

export type LoginForm = { identifier: string; password: string };
export type PasswordForm = { currentPassword: string; newPassword: string; confirmPassword: string };
export type OperatorForm = {
  username: string;
  email: string;
  name: string;
  initialPassword: string;
  confirmPassword: string;
};
export type ResetForm = { initialPassword: string; confirmPassword: string };
