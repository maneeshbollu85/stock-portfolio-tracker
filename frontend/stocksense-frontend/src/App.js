import React, { useState, useEffect, useCallback, useRef } from 'react';
import axios from 'axios';
import {
  PieChart, Pie, Cell, Tooltip, ResponsiveContainer,
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Legend
} from 'recharts';
import './App.css';

const API = 'http://localhost:8081/api';

// ─── Axios interceptor: attach JWT to every request ───
axios.interceptors.request.use(config => {
  const token = localStorage.getItem('token');
  if (token && token !== 'null' && token !== 'undefined') {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

const COLORS = ['#3b82f6','#10b981','#f59e0b','#8b5cf6','#ef4444','#06b6d4','#84cc16'];

// ─── AUTH PAGE ───────────────────────────────────────────
function AuthPage({ onLogin }) {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ username: '', password: '', email: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handle = async () => {
    setLoading(true); setError('');
    try {
      const url = `${API}/auth/${mode}`;
      const res = await axios.post(url, form);
      localStorage.setItem('token', res.data.token);
      localStorage.setItem('username', res.data.username);
      onLogin(res.data.username);
    } catch (e) {
      setError(e.response?.data?.error || 'Something went wrong');
    }
    setLoading(false);
  };

  return (
    <div className="auth-bg">
      <div className="auth-card">
        <div className="auth-logo">◈ <span>StockSense</span></div>
        <p className="auth-sub">Your intelligent portfolio tracker</p>
        <div className="auth-tabs">
          <button className={mode === 'login' ? 'active' : ''} onClick={() => setMode('login')}>Sign In</button>
          <button className={mode === 'register' ? 'active' : ''} onClick={() => setMode('register')}>Register</button>
        </div>
        <div className="auth-fields">
          <input placeholder="Username" value={form.username}
            onChange={e => setForm({...form, username: e.target.value})}
            onKeyDown={e => e.key === 'Enter' && handle()} />
          {mode === 'register' && (
            <input placeholder="Email" value={form.email}
              onChange={e => setForm({...form, email: e.target.value})} />
          )}
          <input type="password" placeholder="Password" value={form.password}
            onChange={e => setForm({...form, password: e.target.value})}
            onKeyDown={e => e.key === 'Enter' && handle()} />
          {error && <div className="auth-error">{error}</div>}
          <button className="auth-btn" onClick={handle} disabled={loading}>
            {loading ? 'Please wait...' : mode === 'login' ? 'Sign In' : 'Create Account'}
          </button>
        </div>
      </div>
    </div>
  );
}

// ─── STOCK SEARCH INPUT ──────────────────────────────────
function StockSearch({ onSelect }) {
  const [q, setQ] = useState('');
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const timer = useRef(null);

  const search = useCallback((val) => {
    clearTimeout(timer.current);
    if (!val || val.length < 2) { setResults([]); return; }
    timer.current = setTimeout(async () => {
      setLoading(true);
      try {
        const res = await axios.get(`${API}/market/search?q=${val}`);
        const items = (res.data.result || [])
          .filter(r => r.type === 'Common Stock' || r.type === 'EQS')
          .slice(0, 8);
        setResults(items);
      } catch { setResults([]); }
      setLoading(false);
    }, 400);
  }, []);

  const select = async (item) => {
    setQ(item.displaySymbol);
    setResults([]);
    // fetch live price
    try {
      const qr = await axios.get(`${API}/market/quote/${item.symbol}`);
      onSelect({
        symbol: item.displaySymbol,
        companyName: item.description,
        currentPrice: qr.data.c || 0
      });
    } catch {
      onSelect({ symbol: item.displaySymbol, companyName: item.description, currentPrice: 0 });
    }
  };

  return (
    <div className="search-wrap">
      <input
        className="search-input"
        placeholder="Search stock symbol or company... (e.g. AAPL, NSE:RELIANCE)"
        value={q}
        onChange={e => { setQ(e.target.value); search(e.target.value); }}
      />
      {loading && <div className="search-hint">Searching...</div>}
      {results.length > 0 && (
        <div className="search-dropdown">
          {results.map((r, i) => (
            <div key={i} className="search-item" onClick={() => select(r)}>
              <span className="search-sym">{r.displaySymbol}</span>
              <span className="search-desc">{r.description}</span>
            </div>
          ))}
        </div>
      )}
      <div className="search-hint-static">
        💡 Indian stocks: type <b>NSE:RELIANCE</b>, <b>NSE:INFY</b> etc. US stocks: <b>AAPL</b>, <b>TSLA</b>
      </div>
    </div>
  );
}

// ─── MAIN APP ────────────────────────────────────────────
export default function App() {
  const [loggedIn, setLoggedIn] = useState(!!localStorage.getItem('token'));
  const [username, setUsername] = useState(localStorage.getItem('username') || '');
  const [stocks, setStocks] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [watchlist, setWatchlist] = useState([]);
  const [watchPrices, setWatchPrices] = useState({});
  const [activeTab, setActiveTab] = useState('dashboard');
  const [showModal, setShowModal] = useState(false);
  const [modalType, setModalType] = useState('BUY');
  const [form, setForm] = useState({ symbol: '', companyName: '', quantity: '', price: '', currentPrice: '' });
  const [sellForm, setSellForm] = useState({ symbol: '', quantity: '', price: '' });
  const [toast, setToast] = useState('');
  const [priceLoading, setPriceLoading] = useState(false);

  const onLogin = (u) => { setUsername(u); setLoggedIn(true); };
  const logout = () => {
    localStorage.removeItem('token'); localStorage.removeItem('username');
    setLoggedIn(false); setUsername('');
  };

  const showToast = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3500); };
  const fmt = (n) => '₹' + Number(n).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

  const fetchAll = useCallback(async () => {
    try {
      const [s, t, w] = await Promise.all([
        axios.get(`${API}/stocks`),
        axios.get(`${API}/stocks/transactions`),
        axios.get(`${API}/watchlist`)
      ]);
      setStocks(s.data);
      setTransactions(t.data);
      setWatchlist(w.data);
    } catch (e) {
      if (e.response?.status === 401) logout();
    }
  }, []);

  useEffect(() => { if (loggedIn) fetchAll(); }, [loggedIn, fetchAll]);

  // Fetch live prices for watchlist
  useEffect(() => {
    if (!watchlist.length) return;
    const fetchPrices = async () => {
      const prices = {};
      for (const item of watchlist) {
        try {
          const r = await axios.get(`${API}/market/quote/${item.symbol}`);
          prices[item.symbol] = r.data;
        } catch {}
      }
      setWatchPrices(prices);
    };
    fetchPrices();
  }, [watchlist]);

  const refreshPrices = async () => {
    setPriceLoading(true);
    showToast('🔄 Refreshing prices...');
    for (const stock of stocks) {
      try {
        const r = await axios.get(`${API}/market/quote/${stock.symbol}`);
        if (r.data.c && r.data.c > 0) {
          await axios.put(`${API}/stocks/${stock.id}/price`, { currentPrice: r.data.c });
        }
      } catch {}
    }
    await fetchAll();
    setPriceLoading(false);
    showToast('✅ Prices updated!');
  };

  const handleBuy = async () => {
    if (!form.symbol || !form.companyName || !form.quantity || !form.price) {
      showToast('Please fill all required fields'); return;
    }
    try {
      await axios.post(`${API}/stocks/buy`, {
        symbol: form.symbol.toUpperCase(),
        companyName: form.companyName,
        quantity: parseInt(form.quantity),
        price: parseFloat(form.price),
        currentPrice: parseFloat(form.currentPrice) || parseFloat(form.price)
      });
      setForm({ symbol: '', companyName: '', quantity: '', price: '', currentPrice: '' });
      setShowModal(false);
      showToast('✅ Buy order placed!');
      fetchAll();
    } catch { showToast('❌ Buy failed'); }
  };

  const handleSell = async () => {
    if (!sellForm.symbol || !sellForm.quantity || !sellForm.price) {
      showToast('Please fill all fields'); return;
    }
    try {
      const res = await axios.post(`${API}/stocks/sell`, {
        symbol: sellForm.symbol.toUpperCase(),
        quantity: parseInt(sellForm.quantity),
        price: parseFloat(sellForm.price)
      });
      setSellForm({ symbol: '', quantity: '', price: '' });
      setShowModal(false);
      showToast(res.data.includes('success') ? '✅ Sold!' : '❌ ' + res.data);
      fetchAll();
    } catch { showToast('❌ Sell failed'); }
  };

  const addToWatchlist = async (symbol, companyName) => {
    try {
      await axios.post(`${API}/watchlist`, { symbol, companyName });
      showToast(`👁 ${symbol} added to watchlist`);
      fetchAll();
    } catch { showToast('Already in watchlist'); }
  };

  const removeFromWatchlist = async (symbol) => {
    await axios.delete(`${API}/watchlist/${symbol}`);
    fetchAll();
  };

  const openModal = (type, prefillSymbol = '') => {
    setModalType(type);
    if (type === 'SELL' && prefillSymbol) setSellForm({ symbol: prefillSymbol, quantity: '', price: '' });
    setShowModal(true);
  };

  // Calculations
  const totalInvested = stocks.reduce((s, x) => s + x.buyPrice * x.quantity, 0);
  const totalCurrent = stocks.reduce((s, x) => s + x.currentPrice * x.quantity, 0);
  const totalPnL = totalCurrent - totalInvested;
  const pnlPct = totalInvested > 0 ? ((totalPnL / totalInvested) * 100).toFixed(2) : '0.00';

  // Chart data
  const pieData = stocks.map(s => ({ name: s.symbol, value: parseFloat((s.currentPrice * s.quantity).toFixed(2)) }));
  const barData = stocks.map(s => ({
    symbol: s.symbol,
    pnl: parseFloat(((s.currentPrice - s.buyPrice) * s.quantity).toFixed(2))
  }));

  if (!loggedIn) return <AuthPage onLogin={onLogin} />;

  return (
    <div className="app">
      {/* HEADER */}
      <header className="header">
        <div className="logo">
          <span className="logo-icon">◈</span>
          <span className="logo-text">StockSense</span>
          <span className="logo-tag">PORTFOLIO</span>
        </div>
        <nav className="nav">
          {['dashboard','portfolio','watchlist','transactions'].map(tab => (
            <button key={tab} className={`nav-btn ${activeTab === tab ? 'active' : ''}`}
              onClick={() => setActiveTab(tab)}>
              {tab.charAt(0).toUpperCase() + tab.slice(1)}
            </button>
          ))}
        </nav>
        <div className="header-right">
          <button className="refresh-btn" onClick={refreshPrices} disabled={priceLoading} title="Refresh live prices">
            {priceLoading ? '⟳' : '⟳'} Live Prices
          </button>
          <button className="btn-buy" onClick={() => openModal('BUY')}>+ Buy</button>
          <button className="btn-sell" onClick={() => openModal('SELL')}>− Sell</button>
          <div className="user-chip" onClick={logout} title="Click to logout">
            <span className="user-avatar">{username[0]?.toUpperCase()}</span>
            <span className="user-name">{username}</span>
          </div>
        </div>
      </header>

      <main className="main">

        {/* ── DASHBOARD ── */}
        {activeTab === 'dashboard' && (
          <div className="tab-content">
            <div className="page-title">
              <h2>Overview</h2>
              <span className="subtitle">Welcome back, {username}</span>
            </div>

            <div className="kpi-grid">
              <div className="kpi-card">
                <span className="kpi-label">Total Invested</span>
                <span className="kpi-value">{fmt(totalInvested)}</span>
                <span className="kpi-sub">{stocks.length} holdings</span>
              </div>
              <div className="kpi-card">
                <span className="kpi-label">Current Value</span>
                <span className="kpi-value">{fmt(totalCurrent)}</span>
                <span className="kpi-sub">Live portfolio value</span>
              </div>
              <div className={`kpi-card ${totalPnL >= 0 ? 'positive' : 'negative'}`}>
                <span className="kpi-label">Total P&amp;L</span>
                <span className="kpi-value">{totalPnL >= 0 ? '+' : ''}{fmt(totalPnL)}</span>
                <span className={`kpi-pct ${totalPnL >= 0 ? 'up' : 'down'}`}>
                  {totalPnL >= 0 ? '▲' : '▼'} {Math.abs(pnlPct)}%
                </span>
              </div>
              <div className="kpi-card">
                <span className="kpi-label">Transactions</span>
                <span className="kpi-value">{transactions.length}</span>
                <span className="kpi-sub">
                  {transactions.filter(t => t.type==='BUY').length} buys · {transactions.filter(t => t.type==='SELL').length} sells
                </span>
              </div>
            </div>

            {/* CHARTS ROW */}
            {stocks.length > 0 && (
              <div className="charts-row">
                <div className="chart-card">
                  <div className="chart-title">Portfolio Allocation</div>
                  <ResponsiveContainer width="100%" height={240}>
                    <PieChart>
                      <Pie data={pieData} cx="50%" cy="50%" innerRadius={60} outerRadius={90}
                        dataKey="value" paddingAngle={3}>
                        {pieData.map((_, i) => <Cell key={i} fill={COLORS[i % COLORS.length]} />)}
                      </Pie>
                      <Tooltip formatter={(v) => fmt(v)} contentStyle={{ background: '#111827', border: '1px solid #1f2d45', borderRadius: 8, color: '#e2e8f0' }} />
                    </PieChart>
                  </ResponsiveContainer>
                  <div className="pie-legend">
                    {pieData.map((d, i) => (
                      <span key={i} className="pie-legend-item">
                        <span className="pie-dot" style={{ background: COLORS[i % COLORS.length] }}></span>
                        {d.name}
                      </span>
                    ))}
                  </div>
                </div>

                <div className="chart-card">
                  <div className="chart-title">Profit / Loss by Stock</div>
                  <ResponsiveContainer width="100%" height={240}>
                    <BarChart data={barData} margin={{ top: 10, right: 10, left: 10, bottom: 0 }}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#1f2d45" />
                      <XAxis dataKey="symbol" tick={{ fill: '#64748b', fontSize: 12 }} axisLine={false} tickLine={false} />
                      <YAxis tick={{ fill: '#64748b', fontSize: 11 }} axisLine={false} tickLine={false} />
                      <Tooltip formatter={(v) => fmt(v)} contentStyle={{ background: '#111827', border: '1px solid #1f2d45', borderRadius: 8, color: '#e2e8f0' }} />
                      <Bar dataKey="pnl" name="P&L" radius={[4,4,0,0]}>
                        {barData.map((d, i) => <Cell key={i} fill={d.pnl >= 0 ? '#10b981' : '#ef4444'} />)}
                      </Bar>
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            )}

            {/* Holdings */}
            <div className="section-card">
              <div className="section-header"><h3>Holdings Breakdown</h3></div>
              {stocks.length === 0 ? <div className="empty-state">No holdings yet. Click <b>Buy</b> to add your first stock.</div> : (
                <div className="holdings-list">
                  {stocks.map(s => {
                    const invested = s.buyPrice * s.quantity;
                    const current = s.currentPrice * s.quantity;
                    const pnl = current - invested;
                    const pct = invested > 0 ? ((pnl/invested)*100).toFixed(2) : '0.00';
                    const barW = totalCurrent > 0 ? ((current/totalCurrent)*100).toFixed(1) : 0;
                    return (
                      <div className="holding-row" key={s.id}>
                        <div className="holding-left">
                          <span className="holding-badge">{s.symbol.replace('NSE:','').replace('BSE:','').slice(0,2)}</span>
                          <div>
                            <div className="holding-sym">{s.symbol}</div>
                            <div className="holding-name">{s.companyName}</div>
                          </div>
                        </div>
                        <div className="holding-bar-wrap">
                          <div className="holding-bar" style={{ width: `${barW}%` }}></div>
                          <span className="holding-bar-pct">{barW}%</span>
                        </div>
                        <div className="holding-right">
                          <div className="holding-val">{fmt(current)}</div>
                          <div className={`holding-pnl ${pnl >= 0 ? 'up' : 'down'}`}>{pnl >= 0 ? '▲' : '▼'} {Math.abs(pct)}%</div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Recent Activity */}
            <div className="section-card">
              <div className="section-header"><h3>Recent Activity</h3></div>
              {transactions.length === 0 ? <div className="empty-state">No transactions yet.</div> : (
                <table className="data-table">
                  <thead><tr><th>Symbol</th><th>Type</th><th>Qty</th><th>Price</th><th>Date</th></tr></thead>
                  <tbody>
                    {[...transactions].reverse().slice(0,5).map(t => (
                      <tr key={t.id}>
                        <td><b>{t.symbol}</b></td>
                        <td><span className={`badge ${t.type==='BUY' ? 'badge-buy':'badge-sell'}`}>{t.type}</span></td>
                        <td>{t.quantity}</td>
                        <td>{fmt(t.price)}</td>
                        <td className="muted">{new Date(t.transactionDate).toLocaleDateString('en-IN')}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        )}

        {/* ── PORTFOLIO ── */}
        {activeTab === 'portfolio' && (
          <div className="tab-content">
            <div className="page-title"><h2>My Portfolio</h2><span className="subtitle">{stocks.length} active holdings</span></div>
            <div className="section-card">
              {stocks.length === 0 ? <div className="empty-state">No holdings. Use Buy to add stocks.</div> : (
                <table className="data-table">
                  <thead>
                    <tr><th>Symbol</th><th>Company</th><th>Qty</th><th>Avg Buy</th><th>Current</th><th>Invested</th><th>Value</th><th>P&amp;L</th><th>Actions</th></tr>
                  </thead>
                  <tbody>
                    {stocks.map(s => {
                      const inv = s.buyPrice * s.quantity;
                      const cur = s.currentPrice * s.quantity;
                      const pnl = cur - inv;
                      const pct = inv > 0 ? ((pnl/inv)*100).toFixed(2) : '0.00';
                      return (
                        <tr key={s.id}>
                          <td><div className="sym-cell"><span className="holding-badge sm">{s.symbol.slice(0,2)}</span><b>{s.symbol}</b></div></td>
                          <td className="muted">{s.companyName}</td>
                          <td>{s.quantity}</td>
                          <td>{fmt(s.buyPrice)}</td>
                          <td>{fmt(s.currentPrice)}</td>
                          <td>{fmt(inv)}</td>
                          <td>{fmt(cur)}</td>
                          <td><span className={pnl >= 0 ? 'up':'down'}>{pnl >= 0 ? '+':''}{fmt(pnl)}<br/><small>{pnl>=0?'▲':'▼'} {Math.abs(pct)}%</small></span></td>
                          <td className="action-cell">
                            <button className="tbl-btn-sell" onClick={() => openModal('SELL', s.symbol)}>Sell</button>
                            <button className="tbl-btn-watch" onClick={() => addToWatchlist(s.symbol, s.companyName)}>+ Watch</button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                  <tfoot>
                    <tr className="total-row">
                      <td colSpan="5"><b>TOTAL</b></td>
                      <td><b>{fmt(totalInvested)}</b></td>
                      <td><b>{fmt(totalCurrent)}</b></td>
                      <td><span className={totalPnL>=0?'up':'down'}><b>{totalPnL>=0?'+':''}{fmt(totalPnL)}</b><br/><small>{totalPnL>=0?'▲':'▼'} {Math.abs(pnlPct)}%</small></span></td>
                      <td></td>
                    </tr>
                  </tfoot>
                </table>
              )}
            </div>
          </div>
        )}

        {/* ── WATCHLIST ── */}
        {activeTab === 'watchlist' && (
          <div className="tab-content">
            <div className="page-title"><h2>Watchlist</h2><span className="subtitle">Track stocks before buying</span></div>

            {/* Add to watchlist */}
            <div className="section-card watch-add-card">
              <div className="section-header"><h3>Add to Watchlist</h3></div>
              <div style={{ padding: '16px 24px' }}>
                <StockSearch onSelect={item => addToWatchlist(item.symbol, item.companyName)} />
              </div>
            </div>

            <div className="section-card">
              <div className="section-header">
                <h3>Watching {watchlist.length} Stocks</h3>
              </div>
              {watchlist.length === 0 ? <div className="empty-state">Search and add stocks to your watchlist above.</div> : (
                <table className="data-table">
                  <thead><tr><th>Symbol</th><th>Company</th><th>Price</th><th>Change</th><th>High</th><th>Low</th><th>Action</th></tr></thead>
                  <tbody>
                    {watchlist.map(item => {
                      const q = watchPrices[item.symbol] || {};
                      const hasData = q.c && q.c > 0;
                      return (
                        <tr key={item.id}>
                          <td><b>{item.symbol}</b></td>
                          <td className="muted">{item.companyName}</td>
                          <td>{hasData ? fmt(q.c) : <span className="muted">—</span>}</td>
                          <td>{hasData ? <span className={q.d >= 0 ? 'up':'down'}>{q.d >= 0 ? '+':''}{q.d?.toFixed(2)} ({q.dp?.toFixed(2)}%)</span> : <span className="muted">—</span>}</td>
                          <td className="muted">{hasData ? fmt(q.h) : '—'}</td>
                          <td className="muted">{hasData ? fmt(q.l) : '—'}</td>
                          <td className="action-cell">
                            <button className="tbl-btn-buy" onClick={() => { openModal('BUY'); }}>Buy</button>
                            <button className="tbl-btn-sell" onClick={() => removeFromWatchlist(item.symbol)}>Remove</button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        )}

        {/* ── TRANSACTIONS ── */}
        {activeTab === 'transactions' && (
          <div className="tab-content">
            <div className="page-title"><h2>Transaction History</h2><span className="subtitle">{transactions.length} total orders</span></div>
            <div className="section-card">
              {transactions.length === 0 ? <div className="empty-state">No transactions yet.</div> : (
                <table className="data-table">
                  <thead><tr><th>#</th><th>Symbol</th><th>Company</th><th>Type</th><th>Qty</th><th>Price</th><th>Total</th><th>Date</th></tr></thead>
                  <tbody>
                    {[...transactions].reverse().map((t, i) => (
                      <tr key={t.id}>
                        <td className="muted">{transactions.length - i}</td>
                        <td><b>{t.symbol}</b></td>
                        <td className="muted">{t.companyName}</td>
                        <td><span className={`badge ${t.type==='BUY'?'badge-buy':'badge-sell'}`}>{t.type}</span></td>
                        <td>{t.quantity}</td>
                        <td>{fmt(t.price)}</td>
                        <td>{fmt(t.price * t.quantity)}</td>
                        <td className="muted">{new Date(t.transactionDate).toLocaleString('en-IN')}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        )}
      </main>

      {/* ── MODAL ── */}
      {showModal && (
        <div className="modal-overlay" onClick={() => setShowModal(false)}>
          <div className="modal" onClick={e => e.stopPropagation()}>
            <div className="modal-header">
              <span className={`modal-title ${modalType==='BUY'?'buy-title':'sell-title'}`}>
                {modalType==='BUY' ? '▲ Place Buy Order' : '▼ Place Sell Order'}
              </span>
              <button className="modal-close" onClick={() => setShowModal(false)}>✕</button>
            </div>
            {modalType === 'BUY' ? (
              <div className="modal-body">
                <StockSearch onSelect={item => setForm({ ...form, symbol: item.symbol, companyName: item.companyName, currentPrice: item.currentPrice })} />
                <div className="field-row">
                  <div className="field-group">
                    <label>Symbol *</label>
                    <input placeholder="e.g. NSE:RELIANCE" value={form.symbol} onChange={e => setForm({...form, symbol: e.target.value})} />
                  </div>
                  <div className="field-group">
                    <label>Company Name *</label>
                    <input placeholder="Auto-filled from search" value={form.companyName} onChange={e => setForm({...form, companyName: e.target.value})} />
                  </div>
                </div>
                <div className="field-row">
                  <div className="field-group">
                    <label>Quantity *</label>
                    <input type="number" placeholder="0" value={form.quantity} onChange={e => setForm({...form, quantity: e.target.value})} />
                  </div>
                  <div className="field-group">
                    <label>Buy Price (₹) *</label>
                    <input type="number" placeholder="0.00" value={form.price} onChange={e => setForm({...form, price: e.target.value})} />
                  </div>
                </div>
                <div className="field-group">
                  <label>Current Market Price (₹) <span className="label-hint">auto-filled from search</span></label>
                  <input type="number" value={form.currentPrice} onChange={e => setForm({...form, currentPrice: e.target.value})} />
                </div>
                {form.quantity && form.price && (
                  <div className="order-preview">Order Value: <b>{fmt(parseFloat(form.quantity||0)*parseFloat(form.price||0))}</b></div>
                )}
                <button className="modal-btn buy-btn" onClick={handleBuy}>Confirm Buy</button>
              </div>
            ) : (
              <div className="modal-body">
                <div className="field-group">
                  <label>Symbol *</label>
                  <input placeholder="e.g. NSE:RELIANCE" value={sellForm.symbol} onChange={e => setSellForm({...sellForm, symbol: e.target.value})} />
                </div>
                <div className="field-row">
                  <div className="field-group">
                    <label>Quantity *</label>
                    <input type="number" placeholder="0" value={sellForm.quantity} onChange={e => setSellForm({...sellForm, quantity: e.target.value})} />
                  </div>
                  <div className="field-group">
                    <label>Sell Price (₹) *</label>
                    <input type="number" placeholder="0.00" value={sellForm.price} onChange={e => setSellForm({...sellForm, price: e.target.value})} />
                  </div>
                </div>
                {sellForm.quantity && sellForm.price && (
                  <div className="order-preview sell-preview">Order Value: <b>{fmt(parseFloat(sellForm.quantity||0)*parseFloat(sellForm.price||0))}</b></div>
                )}
                <button className="modal-btn sell-btn" onClick={handleSell}>Confirm Sell</button>
              </div>
            )}
          </div>
        </div>
      )}

      {toast && <div className="toast">{toast}</div>}
    </div>
  );
}