import { FormEvent, useCallback, useEffect, useMemo, useState } from 'react';
import { api, clearToken, Customer, getToken, Payment, Product, Reconciliation, saveToken, SalesOrder, StockMovement, zar } from './api';

type Tab = 'overview' | 'inventory' | 'customers' | 'orders' | 'payments';

function App() {
  const [token, setToken] = useState<string | null>(getToken());
  const [email, setEmail] = useState('admin@harbourops.local');
  const [password, setPassword] = useState('ChangeMe-For-Local-Only!');
  const [activeTab, setActiveTab] = useState<Tab>('overview');
  const [products, setProducts] = useState<Product[]>([]);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [orders, setOrders] = useState<SalesOrder[]>([]);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [movements, setMovements] = useState<StockMovement[]>([]);
  const [movementForm, setMovementForm] = useState({ productId: '', movementType: 'RECEIVED', quantity: '1', reason: '', reference: '' });
  const [reconciliation, setReconciliation] = useState<Reconciliation | null>(null);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [productForm, setProductForm] = useState({ sku: '', name: '', description: '', unitPrice: '99.90', quantityOnHand: '10', reorderLevel: '3' });
  const [editingProductId, setEditingProductId] = useState<string | null>(null);
  const [customerForm, setCustomerForm] = useState({ name: '', email: '', phone: '' });
  const [editingCustomerId, setEditingCustomerId] = useState<string | null>(null);
  const [editingOrderId, setEditingOrderId] = useState<string | null>(null);
  const [orderForm, setOrderForm] = useState({ customerId: '', productId: '', quantity: '1' });

  const refresh = useCallback(async () => {
    if (!token) return;
    setLoading(true); setError('');
    try {
      const [p, c, o, pay, report, m] = await Promise.all([
        api<Product[]>('/api/products'), api<Customer[]>('/api/customers'), api<SalesOrder[]>('/api/orders'),
        api<Payment[]>('/api/payments'), api<Reconciliation>('/api/reports/reconciliation'), api<StockMovement[]>('/api/inventory/movements')
      ]);
      setProducts(p); setCustomers(c); setOrders(o); setPayments(pay); setReconciliation(report); setMovements(m);
      setOrderForm(old => ({ ...old, customerId: old.customerId || c[0]?.id || '', productId: old.productId || p[0]?.id || '' }));
      setMovementForm(old => ({ ...old, productId: old.productId || p[0]?.id || '' }));
    } catch (e) {
      const message = e instanceof Error ? e.message : 'Unable to load HarbourOps';
      setError(message);
      if (message.toLowerCase().includes('unauthorized') || message.includes('401')) signOut();
    } finally { setLoading(false); }
  }, [token]);

  useEffect(() => { if (token) void refresh(); }, [token, refresh]);

  async function signIn(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError('');
    try {
      const result = await api<{ accessToken: string }>('/api/auth/login', {
        method: 'POST', body: JSON.stringify({ email, password })
      }, null);
      saveToken(result.accessToken); setToken(result.accessToken); setNotice('Welcome back. Your workspace is ready.');
    } catch (e) { setError(e instanceof Error ? e.message : 'Sign in failed'); }
    finally { setBusy(false); }
  }

  function signOut() { clearToken(); setToken(null); setProducts([]); setCustomers([]); setOrders([]); setPayments([]); setReconciliation(null); }

  function startEditingProduct(product: Product) {
    setEditingProductId(product.id);
    setProductForm({
      sku: product.sku, name: product.name, description: product.description ?? '',
      unitPrice: String(product.unitPrice), quantityOnHand: String(product.quantityOnHand),
      reorderLevel: String(product.reorderLevel)
    });
    setError(''); setNotice('');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  function cancelProductEdit() {
    setEditingProductId(null);
    setProductForm({ sku: '', name: '', description: '', unitPrice: '99.90', quantityOnHand: '10', reorderLevel: '3' });
  }

  async function submitProduct(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    const payload = {
      ...productForm, unitPrice: Number(productForm.unitPrice),
      quantityOnHand: Number(productForm.quantityOnHand), reorderLevel: Number(productForm.reorderLevel)
    };
    try {
      if (editingProductId) {
        await api<Product>(`/api/products/${editingProductId}`, { method: 'PUT', body: JSON.stringify(payload) });
        setNotice('Product updated successfully.');
      } else {
        await api<Product>('/api/products', { method: 'POST', body: JSON.stringify(payload) });
        setNotice('Product added to inventory.');
      }
      cancelProductEdit();
      await refresh();
    } catch (e) { setError(e instanceof Error ? e.message : 'Could not save product'); }
    finally { setBusy(false); }
  }

  function startEditingCustomer(customer: Customer) {
    setEditingCustomerId(customer.id);
    setCustomerForm({ name: customer.name, email: customer.email, phone: customer.phone ?? '' });
    setError(''); setNotice('');
  }

  function cancelCustomerEdit() {
    setEditingCustomerId(null); setCustomerForm({ name: '', email: '', phone: '' });
  }

  async function submitCustomer(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      if (editingCustomerId) {
        await api<Customer>(`/api/customers/${editingCustomerId}`, { method: 'PUT', body: JSON.stringify(customerForm) });
        setNotice('Customer updated successfully.');
      } else {
        await api<Customer>('/api/customers', { method: 'POST', body: JSON.stringify(customerForm) });
        setNotice('Customer created.');
      }
      cancelCustomerEdit(); await refresh();
    } catch (e) { setError(e instanceof Error ? e.message : 'Could not save customer'); }
    finally { setBusy(false); }
  }

  function startEditingOrder(order: SalesOrder) {
    if (order.status !== 'PENDING_PAYMENT' || order.items.length !== 1) return;
    setEditingOrderId(order.id);
    setOrderForm({ customerId: order.customerId, productId: order.items[0].productId, quantity: String(order.items[0].quantity) });
    setError(''); setNotice('');
  }

  function cancelOrderEdit() {
    setEditingOrderId(null);
    setOrderForm(old => ({ customerId: customers[0]?.id ?? '', productId: products.find(p => p.quantityOnHand > 0)?.id ?? '', quantity: '1' }));
  }

  async function submitOrder(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      const payload = { customerId: orderForm.customerId, items: [{ productId: orderForm.productId, quantity: Number(orderForm.quantity) }] };
      if (editingOrderId) {
        await api<SalesOrder>(`/api/orders/${editingOrderId}`, { method: 'PUT', body: JSON.stringify(payload) });
        setNotice('Order updated and stock reservations adjusted.');
      } else {
        await api<SalesOrder>('/api/orders', { method: 'POST', body: JSON.stringify(payload) });
        setNotice('Order created and stock reserved.');
      }
      cancelOrderEdit(); await refresh(); setActiveTab('orders');
    } catch (e) { setError(e instanceof Error ? e.message : 'Could not save order'); }
    finally { setBusy(false); }
  }


  async function submitMovement(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      await api<StockMovement>('/api/inventory/movements', { method: 'POST', body: JSON.stringify({
        productId: movementForm.productId, movementType: movementForm.movementType,
        quantity: Number(movementForm.quantity), reason: movementForm.reason, reference: movementForm.reference || null
      }) });
      setNotice('Stock movement recorded and inventory updated.');
      setMovementForm(old => ({ ...old, quantity: '1', reason: '', reference: '' }));
      await refresh();
    } catch (e) { setError(e instanceof Error ? e.message : 'Could not record stock movement'); }
    finally { setBusy(false); }
  }

  async function payOrder(order: SalesOrder, simulateFailure = false) {
    setBusy(true); setError(''); setNotice('');
    try {
      await api(`/api/orders/${order.id}/payments`, {
        method: 'POST', headers: { 'Idempotency-Key': `web-demo-${order.id}` },
        body: JSON.stringify({ simulateFailure })
      });
      setNotice(simulateFailure ? 'Payment failure simulated; stock was released.' : 'Payment successful. Order marked as paid.');
      await refresh();
    } catch (e) { setError(e instanceof Error ? e.message : 'Payment simulation failed'); }
    finally { setBusy(false); }
  }

  const lowStock = useMemo(() => products.filter(p => p.lowStock), [products]);
  const paidRevenue = useMemo(() => orders.filter(o => o.status === 'PAID').reduce((sum, o) => sum + o.totalAmount, 0), [orders]);

  if (!token) return (
    <main className="login-shell">
      <section className="login-card">
        <div className="brand-mark">H</div>
        <p className="eyebrow">HARBOUROPS / MERCHANT WORKSPACE</p>
        <h1>Good business starts with a clear view.</h1>
        <p className="muted">Inventory, orders and payment tracking for independent retailers.</p>
        {error && <div className="alert error">{error}</div>}
        <form onSubmit={signIn} className="stack-form">
          <label>Email address<input type="email" value={email} onChange={e => setEmail(e.target.value)} required /></label>
          <label>Password<input type="password" value={password} onChange={e => setPassword(e.target.value)} required /></label>
          <button className="primary-button" disabled={busy}>{busy ? 'Signing in…' : 'Sign in to workspace'}</button>
        </form>
        <p className="helper">Local demo account is prefilled. Change the password before sharing a deployment.</p>
      </section>
    </main>
  );

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand-lockup"><div className="brand-mark small">H</div><div><strong>HarbourOps</strong><span>MERCHANT WORKSPACE</span></div></div>
        <div className="workspace-label">WORKSPACE</div>
        <nav>
          {(['overview', 'inventory', 'customers', 'orders', 'payments'] as Tab[]).map(tab => (
            <button key={tab} className={`nav-item ${activeTab === tab ? 'active' : ''}`} onClick={() => setActiveTab(tab)}>
              <span className="nav-dot" />{tab[0].toUpperCase() + tab.slice(1)}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom"><div className="status-line"><span className="online-dot"/> API connected</div><button className="logout-button" onClick={signOut}>Sign out ↗</button></div>
      </aside>

      <main className="main-content">
        <header className="topbar"><div><p className="eyebrow">CAPE TOWN / SOUTH AFRICA</p><h2>{activeTab === 'overview' ? 'Overview' : activeTab[0].toUpperCase() + activeTab.slice(1)}</h2></div><div className="topbar-right"><span className="today-label">Merchant operations</span><div className="avatar">AD</div></div></header>
        {error && <div className="alert error dismissible">{error}<button onClick={() => setError('')}>×</button></div>}
        {notice && <div className="alert success dismissible">{notice}<button onClick={() => setNotice('')}>×</button></div>}
        {loading && <div className="loading-line">Syncing workspace…</div>}

        {activeTab === 'overview' && <>
          <section className="welcome-row"><div><h1>Your business, at a glance.</h1><p className="muted">A live snapshot of your products, customers and orders.</p></div><button className="secondary-button" onClick={() => void refresh()}>↻ Refresh data</button></section>
          <section className="metric-grid">
            <Metric label="Active products" value={products.length.toString()} detail={`${lowStock.length} need attention`} />
            <Metric label="Customers" value={customers.length.toString()} detail="Registered accounts" />
            <Metric label="Orders" value={orders.length.toString()} detail={`${orders.filter(o => o.status === 'PENDING_PAYMENT').length} awaiting payment`} />
            <Metric label="Paid order value" value={zar(paidRevenue)} detail="Simulated payment total" />
          </section>
          <section className="content-grid">
            <div className="panel"><div className="panel-heading"><div><p className="eyebrow">RECENT ACTIVITY</p><h3>Latest orders</h3></div><button className="text-button" onClick={() => setActiveTab('orders')}>View all →</button></div>
              {orders.length === 0 ? <EmptyState text="No orders yet. Create a customer and place your first order."/> : <div className="table-wrap"><table><thead><tr><th>Order</th><th>Customer</th><th>Status</th><th className="right">Total</th></tr></thead><tbody>{orders.slice(0, 5).map(o => <tr key={o.id}><td className="strong">{o.orderNumber}</td><td>{o.customerName}</td><td><Status status={o.status}/></td><td className="right">{zar(o.totalAmount)}</td></tr>)}</tbody></table></div>}
            </div>
            <div className="panel"><div className="panel-heading"><div><p className="eyebrow">STOCK CONTROL</p><h3>Reorder watch</h3></div><span className="count-pill">{lowStock.length}</span></div>
              {lowStock.length === 0 ? <EmptyState text="Stock levels look healthy."/> : <div className="watch-list">{lowStock.slice(0, 6).map(p => <div className="watch-item" key={p.id}><div><strong>{p.name}</strong><small>{p.sku}</small></div><span>{p.quantityOnHand} left</span></div>)}</div>}
            </div>
          </section>
          <section className="panel quick-panel"><div><p className="eyebrow">QUICK ACTION</p><h3>Keep operations moving</h3><p className="muted">Add stock, register a customer or create an order.</p></div><div className="quick-actions"><button className="secondary-button" onClick={() => setActiveTab('inventory')}>Manage inventory</button><button className="secondary-button" onClick={() => setActiveTab('customers')}>Add customer</button><button className="primary-button compact" onClick={() => setActiveTab('orders')}>Create order</button></div></section>
        </>}

        {activeTab === 'inventory' && <> <section className="page-grid"><div className="panel form-panel"><div className="panel-heading"><div><p className="eyebrow">CATALOGUE</p><h3>{editingProductId ? 'Edit product' : 'Add a product'}</h3></div>{editingProductId && <button type="button" className="text-button" onClick={cancelProductEdit}>Cancel</button>}</div><form className="stack-form" onSubmit={submitProduct}>
          <label>SKU<input value={productForm.sku} onChange={e => setProductForm({...productForm, sku: e.target.value})} required maxLength={40} placeholder="HBR-COF-001"/></label>
          <label>Product name<input value={productForm.name} onChange={e => setProductForm({...productForm, name: e.target.value})} required placeholder="House Blend 250g"/></label>
          <label>Description<input value={productForm.description} onChange={e => setProductForm({...productForm, description: e.target.value})} placeholder="Optional description" maxLength={500}/></label>
          <div className="two-fields"><label>Unit price (ZAR)<input type="number" min="0.01" step="0.01" value={productForm.unitPrice} onChange={e => setProductForm({...productForm, unitPrice: e.target.value})} required/></label><label>Stock on hand<input type="number" min="0" step="1" value={productForm.quantityOnHand} onChange={e => setProductForm({...productForm, quantityOnHand: e.target.value})} required/></label></div>
          <label>Reorder level<input type="number" min="0" value={productForm.reorderLevel} onChange={e => setProductForm({...productForm, reorderLevel: e.target.value})} required/></label>
          <button className="primary-button" disabled={busy}>{editingProductId ? 'Save changes' : 'Save product'}</button>
        </form></div><div className="panel table-panel"><div className="panel-heading"><div><p className="eyebrow">STOCK CONTROL</p><h3>Product inventory</h3></div><span className="count-pill">{products.length} products</span></div>
          <div className="table-wrap"><table><thead><tr><th>Product</th><th>SKU</th><th>Price</th><th>On hand</th><th>Status</th><th>Action</th></tr></thead><tbody>{products.map(p => <tr key={p.id}><td className="strong">{p.name}</td><td className="mono">{p.sku}</td><td>{zar(p.unitPrice)}</td><td>{p.quantityOnHand}</td><td>{p.lowStock ? <span className="stock-low">Reorder</span> : <span className="stock-ok">Healthy</span>}</td><td><button type="button" className="secondary-button compact" onClick={() => startEditingProduct(p)}>Edit</button></td></tr>)}</tbody></table>{products.length === 0 && <EmptyState text="No products yet. Add your first product using the form."/>}</div></div></section>
          <section className="page-grid movement-grid"><div className="panel form-panel"><div className="panel-heading"><div><p className="eyebrow">STOCK CONTROL</p><h3>Record stock movement</h3></div></div><form className="stack-form" onSubmit={submitMovement}>
            <label>Product<select value={movementForm.productId} onChange={e => setMovementForm({...movementForm, productId: e.target.value})} required><option value="">Select product</option>{products.map(p => <option key={p.id} value={p.id}>{p.name} · {p.quantityOnHand} on hand</option>)}</select></label>
            <label>Movement type<select value={movementForm.movementType} onChange={e => setMovementForm({...movementForm, movementType: e.target.value})}><option value="RECEIVED">New stock received (+)</option><option value="CUSTOMER_RETURN">Customer return (+)</option><option value="DAMAGED">Damaged stock (-)</option><option value="MANUAL_ADJUSTMENT_INCREASE">Stock-count correction (+)</option><option value="MANUAL_ADJUSTMENT_DECREASE">Stock-count correction (-)</option></select></label>
            <label>Quantity<input type="number" min="1" step="1" value={movementForm.quantity} onChange={e => setMovementForm({...movementForm, quantity: e.target.value})} required /></label>
            <label>Reason<input value={movementForm.reason} onChange={e => setMovementForm({...movementForm, reason: e.target.value})} required maxLength={300} placeholder="e.g. Supplier delivery received" /></label>
            <label>Reference (optional)<input value={movementForm.reference} onChange={e => setMovementForm({...movementForm, reference: e.target.value})} maxLength={100} placeholder="e.g. Delivery note DN-104" /></label>
            <p className="helper">Sales reservations and failed-payment stock releases are recorded automatically. This form is for deliveries, returns, damage and stock-count corrections.</p>
            <button className="primary-button" disabled={busy || !products.length}>Record movement</button>
          </form></div><div className="panel table-panel"><div className="panel-heading"><div><p className="eyebrow">AUDIT TRAIL</p><h3>Recent stock movements</h3></div><span className="count-pill">Latest {movements.length}</span></div><div className="table-wrap"><table><thead><tr><th>Date</th><th>Product</th><th>Movement</th><th>Change</th><th>Reason / reference</th><th>Recorded by</th></tr></thead><tbody>{movements.map(m => <tr key={m.id}><td>{new Date(m.createdAt).toLocaleString('en-ZA')}</td><td className="strong">{m.productName}</td><td>{m.movementType.replaceAll('_', ' ').toLowerCase()}</td><td style={{color:m.quantityDelta > 0 ? '#28765d' : '#ae4c42',fontWeight:700}}>{m.quantityDelta > 0 ? '+' : ''}{m.quantityDelta}</td><td>{m.reason}{m.reference ? ` · ${m.reference}` : ''}</td><td>{m.recordedBy}</td></tr>)}</tbody></table>{movements.length === 0 && <EmptyState text="No stock movements recorded yet."/>}</div></div></section>
        </>}

        {activeTab === 'customers' && <section className="page-grid"><div className="panel form-panel"><div className="panel-heading"><div><p className="eyebrow">CUSTOMER RECORDS</p><h3>{editingCustomerId ? 'Edit customer' : 'Add a customer'}</h3></div>{editingCustomerId && <button type="button" className="text-button" onClick={cancelCustomerEdit}>Cancel</button>}</div><form className="stack-form" onSubmit={submitCustomer}>
          <label>Full name<input value={customerForm.name} onChange={e => setCustomerForm({...customerForm, name: e.target.value})} required placeholder="Avery Jacobs"/></label>
          <label>Email<input type="email" value={customerForm.email} onChange={e => setCustomerForm({...customerForm, email: e.target.value})} required placeholder="avery@example.test"/></label>
          <label>Phone<input value={customerForm.phone} onChange={e => setCustomerForm({...customerForm, phone: e.target.value})} placeholder="+27 21 555 0101"/></label>
          <button className="primary-button" disabled={busy}>{editingCustomerId ? 'Save customer changes' : 'Save customer'}</button>
        </form></div><div className="panel table-panel"><div className="panel-heading"><div><p className="eyebrow">CUSTOMER DIRECTORY</p><h3>Registered customers</h3></div><span className="count-pill">{customers.length}</span></div><div className="table-wrap"><table><thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>Action</th></tr></thead><tbody>{customers.map(c => <tr key={c.id}><td className="strong">{c.name}</td><td>{c.email}</td><td>{c.phone || '—'}</td><td><button type="button" className="secondary-button compact" onClick={() => startEditingCustomer(c)}>Edit</button></td></tr>)}</tbody></table>{customers.length === 0 && <EmptyState text="Your customer directory is empty."/>}</div></div></section>}

        {activeTab === 'orders' && <section className="orders-layout"><div className="panel"><div className="panel-heading"><div><p className="eyebrow">SALES</p><h3>{editingOrderId ? 'Edit order' : 'Create an order'}</h3></div>{editingOrderId && <button type="button" className="text-button" onClick={cancelOrderEdit}>Cancel</button>}</div><form className="stack-form" onSubmit={submitOrder}>
          <label>Customer<select value={orderForm.customerId} onChange={e => setOrderForm({...orderForm, customerId: e.target.value})} required><option value="">Select customer</option>{customers.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
          <label>Product<select value={orderForm.productId} onChange={e => setOrderForm({...orderForm, productId: e.target.value})} required><option value="">Select product</option>{products.map(p => <option key={p.id} value={p.id} disabled={p.quantityOnHand < 1 && p.id !== orderForm.productId}>{p.name} · {p.quantityOnHand} available</option>)}</select></label>
          <label>Quantity<input type="number" min="1" step="1" value={orderForm.quantity} onChange={e => setOrderForm({...orderForm, quantity: e.target.value})} required/></label>
          <p className="helper">Stock is reserved when an order is created. A failed simulated payment releases it.</p>
          <button className="primary-button" disabled={busy || !customers.length || !products.length}>{editingOrderId ? 'Save order changes' : 'Create order'}</button>
        </form></div><div className="panel"><div className="panel-heading"><div><p className="eyebrow">ORDER MANAGEMENT</p><h3>Recent orders</h3></div><span className="count-pill">{orders.length}</span></div>
          <div className="order-list">{orders.map(order => <article className="order-card" key={order.id}><div className="order-top"><div><strong>{order.orderNumber}</strong><small>{order.customerName} · {new Date(order.createdAt).toLocaleString('en-ZA')}</small></div><Status status={order.status}/></div><div className="order-lines">{order.items.map((item, i) => <span key={`${order.id}-${i}`}>{item.quantity} × {item.productName}</span>)}</div><div className="order-bottom"><strong>{zar(order.totalAmount)}</strong>{order.status === 'PENDING_PAYMENT' && <div className="order-actions"><button type="button" className="secondary-button compact" disabled={busy || order.items.length !== 1} onClick={() => startEditingOrder(order)}>Edit order</button><button className="primary-button compact" disabled={busy} onClick={() => void payOrder(order, false)}>Simulate payment</button><button className="danger-button" disabled={busy} onClick={() => void payOrder(order, true)}>Simulate failure</button></div>}</div></article>)}{orders.length === 0 && <EmptyState text="No orders yet. Create your first order here."/>}</div>
        </div></section>}
        {activeTab === 'payments' && <section className="payments-page">
          <div className="metric-grid three-metrics">
            <Metric label="Transactions" value={(reconciliation?.totalPayments ?? 0).toString()} detail="All recorded attempts" />
            <Metric label="Successful value" value={zar(reconciliation?.successfulValue ?? 0)} detail={`${reconciliation?.successfulPayments ?? 0} successful payments`} />
            <Metric label="Failed value" value={zar(reconciliation?.failedValue ?? 0)} detail={`${reconciliation?.failedPayments ?? 0} failed attempts`} />
          </div>
          <div className="panel"><div className="panel-heading"><div><p className="eyebrow">PAYMENT RECONCILIATION</p><h3>Transaction history</h3></div><span className="count-pill">{payments.length} records</span></div>
            <div className="table-wrap"><table><thead><tr><th>Reference</th><th>Order</th><th>Customer</th><th>Status</th><th>Date</th><th className="right">Amount</th></tr></thead><tbody>{payments.map(payment => <tr key={payment.id}><td className="mono">{payment.reference}</td><td className="strong">{payment.orderNumber}</td><td>{payment.customerName}</td><td><span className={`status ${payment.status === 'SUCCEEDED' ? 'status-paid' : 'status-payment_failed'}`}>{payment.status.toLowerCase()}</span></td><td>{new Date(payment.createdAt).toLocaleString('en-ZA')}</td><td className="right">{zar(payment.amount)}</td></tr>)}</tbody></table>{payments.length === 0 && <EmptyState text="No payment attempts yet. Create an order and simulate a payment."/>}</div>
          </div>
          <p className="helper report-note">This reconciliation summary is based on the simulator's recorded attempts. It is not a bank statement or evidence of real funds received.</p>
        </section>}

        <footer className="footer">HarbourOps · Portfolio demonstration · Payments are simulated · South Africa (ZAR)</footer>
      </main>
    </div>
  );
}

function Metric({label, value, detail}: {label: string; value: string; detail: string}) {
  return <div className="metric-card"><span>{label}</span><strong>{value}</strong><small>{detail}</small></div>;
}
function Status({status}: {status: string}) {
  const label = status.replaceAll('_', ' ').toLowerCase();
  return <span className={`status status-${status.toLowerCase()}`}>{label}</span>;
}
function EmptyState({text}: {text: string}) { return <div className="empty-state">{text}</div>; }

export default App;
