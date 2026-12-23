/** A failed API call that keeps the HTTP status, so callers can treat 401 differently. */
export class RequestError extends Error {
  readonly status: number;

  constructor(message: string, status: number) {
    super(message);
    this.name = "RequestError";
    this.status = status;
  }
}

export async function request<T>(url: string, options?: RequestInit): Promise<T> {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 25_000);
  try {
    const response = await fetch(url, {
      ...options,
      headers: { "Content-Type": "application/json", ...options?.headers },
      cache: "no-store",
      signal: controller.signal,
    });
    const result = await response.json().catch(() => ({}));
    if (!response.ok) {
      throw new RequestError(result.error || "Request failed. Please try again.", response.status);
    }
    return result as T;
  } catch (cause) {
    if (cause instanceof Error && cause.name === "AbortError") {
      throw new Error("The request timed out. Please try again.");
    }
    throw cause;
  } finally {
    clearTimeout(timeout);
  }
}
