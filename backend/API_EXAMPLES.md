# HarbourOps API examples

All `/api/**` endpoints except `POST /api/auth/login` require `Authorization: Bearer <accessToken>`.

## 1. Login

```http
POST /api/auth/login
Content-Type: application/json

{"email":"admin@harbourops.local","password":"ChangeMe-For-Local-Only!"}
```

Response contains `accessToken`, `tokenType`, `expiresAt`, `email` and `role`.

## 2. Create a product

```http
POST /api/products
Authorization: Bearer <accessToken>
Content-Type: application/json

{
  "sku":"HBR-COF-001",
  "name":"House Blend 250g",
  "description":"Medium roast coffee beans",
  "unitPrice":129.90,
  "quantityOnHand":20,
  "reorderLevel":5
}
```

## 3. Create a customer

```http
POST /api/customers
Authorization: Bearer <accessToken>
Content-Type: application/json

{"name":"Avery Jacobs","email":"avery@example.test","phone":"+27 21 555 0101"}
```

## 4. Place an order

Use the IDs returned by product and customer creation.

```http
POST /api/orders
Authorization: Bearer <accessToken>
Content-Type: application/json

{
  "customerId":"<customer-uuid>",
  "items":[{"productId":"<product-uuid>","quantity":2}]
}
```

The order is created with `PENDING_PAYMENT`, and the requested stock is reserved in the same database transaction.

## 5. Simulate a successful payment

```http
POST /api/orders/<order-uuid>/payments
Authorization: Bearer <accessToken>
Idempotency-Key: demo-payment-001
Content-Type: application/json

{"simulateFailure":false}
```

To demonstrate a failed transaction on a *different new order*, set `simulateFailure` to `true`. Failed payments restore the stock reserved by that order. Repeating a request with the same key and same order returns the previous payment rather than creating another payment record.

## 6. List data

```http
GET /api/products
GET /api/customers
GET /api/orders
```

All examples are for a local demo only. Never include real card numbers, banking credentials or personal customer data in this portfolio.


## 7. View payment history and reconciliation summary

```http
GET /api/payments
GET /api/reports/reconciliation
Authorization: Bearer <accessToken>
```

The reconciliation summary reports the number and value of successful and failed simulator attempts. It is not a bank settlement statement.

### Update a product

`PUT /api/products/{productId}` (ADMIN) accepts the same JSON fields as product creation and returns the updated product. Example:

```json
{
  "sku": "HSC-001",
  "name": "Stainless Steel Water Bottle",
  "description": "Reusable insulated bottle",
  "unitPrice": 199.99,
  "quantityOnHand": 45,
  "reorderLevel": 8
}
```
