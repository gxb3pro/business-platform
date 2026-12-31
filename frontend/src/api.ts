export type Product = {
  id: string; sku: string; name: string; description?: string; unitPrice: number;
  quantityOnHand: number; reorderLevel: number; lowStock: boolean; updatedAt: string;
};
export type Customer = { id: string; name: string; email: string; phone?: string; createdAt: string };
export type OrderItem = { productId: string; productName: string; quantity: number; unitPrice: number; lineTotal: number };
export type Payment = { id: string; orderId: string; orderNumber: string; customerName: string; reference: string; amount: number; status: 'SUCCEEDED' | 'FAILED'; createdAt: string };
export type Reconciliation = { totalPayments: number; successfulPayments: number; failedPayments: number; successfulValue: number; failedValue: number };
export type SalesOrder = {
  id: string; orderNumber: string; customerId: string; customerName: string; status: string;
  totalAmount: number; createdAt: string; items: OrderItem[];
};

const TOKEN_KEY = 'harbourops_access_token';
export const getToken = () => localStorage.getItem(TOKEN_KEY);
export const saveToken = (token: string) => localStorage.setItem(TOKEN_KEY, token);
export const clearToken = () => localStorage.removeItem(TOKEN_KEY);

export async function api<T>(path: string, options: RequestInit = {}, token = getToken()): Promise<T> {
  const headers = new Headers(options.headers);
  headers.set('Content-Type', 'application/json');
  if (token) headers.set('Authorization', `Bearer ${token}`);
  const response = await fetch(path, { ...options, headers });
  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const body = await response.json();
      message = body.detail || body.message || message;
    } catch { /* keep generic response text */ }
    throw new Error(message);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

export const zar = (amount: number) => new Intl.NumberFormat('en-ZA', {
  style: 'currency', currency: 'ZAR', maximumFractionDigits: 2
}).format(amount);

export type StockMovement = { id: string; productId: string; productName: string; sku: string; movementType: string; quantityDelta: number; reason: string; reference?: string; recordedBy: string; createdAt: string };
