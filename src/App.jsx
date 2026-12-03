import { useEffect, useState } from 'react'
import { Routes, Route, Navigate, Link, useNavigate, useLocation } from 'react-router-dom'
import { Package, LayoutDashboard, Truck, Search, Users, LogOut, Menu, X, Plus, RefreshCw, MapPin, CheckCircle2, Clock3, Box } from 'lucide-react'
import api from './api'

const statuses = ['ORDER_CREATED','PICKED_UP','IN_TRANSIT','OUT_FOR_DELIVERY','DELIVERED','FAILED_DELIVERY','RETURNED','CANCELLED']
const pretty = value => (value || '').replaceAll('_',' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase())
const moneyDate = value => value ? new Date(value).toLocaleString() : '—'

function useAuth() {
  const [user,setUser] = useState(() => {
    try { return JSON.parse(localStorage.getItem('logitrack_user')) } catch { return null }
  })
  const login = data => { localStorage.setItem('logitrack_token',data.token); localStorage.setItem('logitrack_user',JSON.stringify(data.user)); setUser(data.user) }
  const logout = () => { localStorage.removeItem('logitrack_token'); localStorage.removeItem('logitrack_user'); setUser(null) }
  return { user, login, logout }
}

function Protected({user,children}) { return user ? children : <Navigate to="/login" replace /> }

function App() {
  const auth = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [mobileOpen,setMobileOpen] = useState(false)
  const logout = () => { auth.logout(); navigate('/login') }
  const publicPage = ['/login','/register','/track'].includes(location.pathname)
  return <div className="app-shell">
    {auth.user && !publicPage && <aside className={`sidebar ${mobileOpen?'open':''}`}>
      <div className="brand"><div className="brand-icon"><Package size={23}/></div><div><b>LogiTrack</b><small>Delivery operations</small></div><button className="mobile-close" onClick={()=>setMobileOpen(false)}><X/></button></div>
      <div className="side-label">WORKSPACE</div>
      <nav>
        <Link onClick={()=>setMobileOpen(false)} to="/dashboard"><LayoutDashboard size={18}/> Dashboard</Link>
        <Link onClick={()=>setMobileOpen(false)} to="/shipments"><Package size={18}/> Shipments</Link>
        {auth.user.role==='ADMIN' && <Link onClick={()=>setMobileOpen(false)} to="/agents"><Users size={18}/> Delivery agents</Link>}
        <Link onClick={()=>setMobileOpen(false)} to="/track"><Search size={18}/> Track a parcel</Link>
      </nav>
      <div className="sidebar-bottom"><div className="user-mini"><div className="avatar">{auth.user.name?.[0]?.toUpperCase()}</div><div><b>{auth.user.name}</b><small>{auth.user.role}</small></div></div><button className="logout" onClick={logout}><LogOut size={17}/> Sign out</button></div>
    </aside>}
    {auth.user && !publicPage && <div className="mobile-top"><button onClick={()=>setMobileOpen(true)}><Menu/></button><b>LogiTrack</b></div>}
    <main className={auth.user && !publicPage ? 'main-content' : 'public-content'}>
      <Routes>
        <Route path="/login" element={<Login onLogin={auth.login}/>}/>
        <Route path="/register" element={<Register/>}/>
        <Route path="/track" element={<TrackPage/>}/>
        <Route path="/dashboard" element={<Protected user={auth.user}><Dashboard user={auth.user}/></Protected>}/>
        <Route path="/shipments" element={<Protected user={auth.user}><Shipments user={auth.user}/></Protected>}/>
        <Route path="/agents" element={<Protected user={auth.user}><Agents user={auth.user}/></Protected>}/>
        <Route path="*" element={<Navigate to={auth.user?'/dashboard':'/login'} replace/>}/>
      </Routes>
    </main>
  </div>
}

function Login({onLogin}) {
  const [form,setForm] = useState({email:'admin@logitrack.com',password:'Admin@123'})
  const [error,setError] = useState('')
  const [busy,setBusy] = useState(false)
  const navigate = useNavigate()
  const submit = async e => { e.preventDefault(); setError(''); setBusy(true); try { const {data}=await api.post('/auth/login',form); onLogin(data); navigate('/dashboard') } catch(err) { setError(err.response?.data?.message || 'Unable to login. Check the backend and credentials.') } finally { setBusy(false) } }
  return <div className="auth-layout"><div className="auth-visual"><div className="visual-brand"><Package size={28}/> LogiTrack</div><div className="visual-copy"><span className="eyebrow">LOGISTICS, MADE SIMPLE</span><h1>Every delivery.<br/>One clear view.</h1><p>Manage shipments, coordinate delivery teams, and keep customers informed from pickup to doorstep.</p><div className="visual-stats"><div><b>01</b><small>Manage</small></div><div><b>02</b><small>Dispatch</small></div><div><b>03</b><small>Deliver</small></div></div></div></div><div className="auth-form-wrap"><form className="auth-form" onSubmit={submit}><div className="form-mark"><Package/></div><span className="eyebrow">WELCOME BACK</span><h2>Sign in to LogiTrack</h2><p className="muted">Enter your account details to continue.</p>{error&&<div className="alert error">{error}</div>}<label>Email address<input type="email" required value={form.email} onChange={e=>setForm({...form,email:e.target.value})}/></label><label>Password<input type="password" required value={form.password} onChange={e=>setForm({...form,password:e.target.value})}/></label><button className="primary full" disabled={busy}>{busy?'Signing in...':'Sign in'}</button><p className="auth-switch">New customer? <Link to="/register">Create an account</Link></p><p className="auth-switch"><Link to="/track">Track a parcel without signing in</Link></p><div className="demo-hint">Demo admin: admin@logitrack.com / Admin@123</div></form></div></div>
}

function Register() {
  const [form,setForm]=useState({name:'',email:'',password:'',phone:''})
  const [message,setMessage]=useState('')
  const [error,setError]=useState('')
  const navigate=useNavigate()
  const submit=async e=>{e.preventDefault();setError('');setMessage('');try{await api.post('/auth/register',form);setMessage('Account created. You can now sign in.');setTimeout(()=>navigate('/login'),1000)}catch(err){setError(err.response?.data?.message||'Registration failed')}} 
  return <div className="simple-auth"><form className="auth-form card" onSubmit={submit}><Link className="back-link" to="/login">← Back to login</Link><div className="form-mark"><Package/></div><span className="eyebrow">CUSTOMER ACCOUNT</span><h2>Create your account</h2><p className="muted">Register to view your shipments and delivery history.</p>{message&&<div className="alert success">{message}</div>}{error&&<div className="alert error">{error}</div>}<label>Full name<input required value={form.name} onChange={e=>setForm({...form,name:e.target.value})}/></label><label>Email<input type="email" required value={form.email} onChange={e=>setForm({...form,email:e.target.value})}/></label><label>Phone<input value={form.phone} onChange={e=>setForm({...form,phone:e.target.value})}/></label><label>Password (minimum 6 characters)<input type="password" minLength="6" required value={form.password} onChange={e=>setForm({...form,password:e.target.value})}/></label><button className="primary full">Create account</button></form></div>
}

function Dashboard({user}) {
  const [stats,setStats]=useState(null)
  const [shipments,setShipments]=useState([])
  const [error,setError]=useState('')
  const load=async()=>{try{const s=await api.get('/shipments');setShipments(s.data);if(user.role==='ADMIN'){const d=await api.get('/dashboard/stats');setStats(d.data)}}catch(e){setError(e.response?.data?.message||'Could not load dashboard')}}
  useEffect(()=>{load()},[])
  const cards=user.role==='ADMIN' ? [{label:'Total shipments',value:stats?.totalShipments??'—',icon:Package},{label:'Delivered',value:stats?.delivered??'—',icon:CheckCircle2},{label:'In transit',value:stats?.inTransit??'—',icon:Truck},{label:'Delivery agents',value:stats?.totalAgents??'—',icon:Users}] : [{label:'My shipments',value:shipments.length,icon:Package},{label:'Delivered',value:shipments.filter(s=>s.status==='DELIVERED').length,icon:CheckCircle2},{label:'In transit',value:shipments.filter(s=>['IN_TRANSIT','OUT_FOR_DELIVERY'].includes(s.status)).length,icon:Truck},{label:'Pending',value:shipments.filter(s=>!['DELIVERED','CANCELLED'].includes(s.status)).length,icon:Clock3}]
  return <div className="page"><PageHeader title={`Good day, ${user.name.split(' ')[0]}`} subtitle={user.role==='ADMIN'?'Here is what is happening across your delivery operations.':'Here is an overview of your shipments.'} action={<Link className="primary button-link" to="/shipments"><Plus size={17}/> View shipments</Link>}/>{error&&<div className="alert error">{error}</div>}<div className="stats-grid">{cards.map((c,i)=><div className="stat-card" key={c.label}><div className={`stat-icon tone-${i}`}><c.icon size={20}/></div><span>{c.label}</span><strong>{c.value}</strong></div>)}</div><section className="panel"><div className="panel-head"><div><h3>Recent shipments</h3><p className="muted">Latest shipment activity</p></div><Link to="/shipments" className="text-link">View all →</Link></div><ShipmentTable shipments={shipments.slice(0,6)}/></section></div>
}

function PageHeader({title,subtitle,action}) { return <div className="page-header"><div><span className="eyebrow">LOGITRACK WORKSPACE</span><h1>{title}</h1><p>{subtitle}</p></div>{action}</div> }

function ShipmentTable({shipments}) {
  if(!shipments.length) return <div className="empty"><Package size={30}/><b>No shipments yet</b><span>New shipments will appear here.</span></div>
  return <div className="table-wrap"><table><thead><tr><th>Tracking ID</th><th>Product</th><th>Receiver</th><th>Delivery agent</th><th>Status</th></tr></thead><tbody>{shipments.map(s=><tr key={s.id}><td className="tracking-id">{s.trackingNumber}</td><td>{s.productName}</td><td>{s.receiverName}</td><td>{s.agentName}</td><td><Status status={s.status}/></td></tr>)}</tbody></table></div>
}
function Status({status}) { const cls=status==='DELIVERED'?'green':status==='IN_TRANSIT'||status==='OUT_FOR_DELIVERY'?'blue':status==='CANCELLED'||status==='FAILED_DELIVERY'?'red':'amber'; return <span className={`status ${cls}`}>{pretty(status)}</span> }

function Shipments({user}) {
  const [items,setItems]=useState([])
  const [agents,setAgents]=useState([])
  const [customers,setCustomers]=useState([])
  const [modal,setModal]=useState(false)
  const [form,setForm]=useState({productName:'',senderName:'',senderPhone:'',receiverName:'',receiverPhone:'',originAddress:'',destinationAddress:'',customerId:''})
  const [error,setError]=useState('')
  const [message,setMessage]=useState('')
  const [tracking,setTracking]=useState('')
  const [statusForm,setStatusForm]=useState({status:'PICKED_UP',location:'',note:''})
  const load=async()=>{try{const r=await api.get('/shipments');setItems(r.data);if(user.role==='ADMIN'){const [a,c]=await Promise.all([api.get('/admin/agents'),api.get('/admin/customers')]);setAgents(a.data);setCustomers(c.data)}}catch(e){setError(e.response?.data?.message||'Unable to load shipments')}}
  useEffect(()=>{load()},[])
  const create=async e=>{e.preventDefault();setError('');try{await api.post('/shipments',{...form,customerId:form.customerId?Number(form.customerId):null});setModal(false);setForm({productName:'',senderName:'',senderPhone:'',receiverName:'',receiverPhone:'',originAddress:'',destinationAddress:'',customerId:''});setMessage('Shipment created successfully');load()}catch(e){setError(e.response?.data?.message||'Could not create shipment')}}
  const assign=async (id,agentId)=>{if(!agentId)return;try{await api.put(`/shipments/${id}/assign/${agentId}`);setMessage('Delivery agent assigned');load()}catch(e){setError(e.response?.data?.message||'Assignment failed')}}
  const updateStatus=async id=>{try{await api.put(`/shipments/${id}/status`,statusForm);setMessage('Shipment status updated');load()}catch(e){setError(e.response?.data?.message||'Status update failed')}}
  const remove=async id=>{if(!confirm('Delete this shipment?'))return;try{await api.delete(`/shipments/${id}`);load()}catch(e){setError(e.response?.data?.message||'Delete failed')}}
  return <div className="page"><PageHeader title="Shipments" subtitle="Create, assign, and monitor parcel deliveries." action={user.role==='ADMIN'?<button className="primary" onClick={()=>setModal(true)}><Plus size={17}/> Create shipment</button>:null}/>{error&&<div className="alert error">{error}</div>}{message&&<div className="alert success">{message}</div>}<section className="panel"><div className="panel-head"><div><h3>All shipments</h3><p className="muted">{items.length} shipment records</p></div><button className="icon-button" onClick={load}><RefreshCw size={17}/></button></div><div className="table-wrap"><table><thead><tr><th>Tracking ID</th><th>Product</th><th>Receiver</th><th>Destination</th><th>Agent / Action</th><th>Status</th><th>Manage</th></tr></thead><tbody>{items.map(s=><tr key={s.id}><td className="tracking-id">{s.trackingNumber}</td><td>{s.productName}</td><td>{s.receiverName}</td><td>{s.destinationAddress}</td><td>{user.role==='ADMIN'?<select className="compact-select" value={s.agentId||''} onChange={e=>assign(s.id,e.target.value)}><option value="">Assign agent</option>{agents.map(a=><option key={a.id} value={a.id}>{a.name}</option>)}</select>:s.agentName}</td><td><Status status={s.status}/></td><td>{user.role==='ADMIN'?<button className="danger-link" onClick={()=>remove(s.id)}>Delete</button>:user.role==='AGENT'?<div className="inline-action"><select value={statusForm.status} onChange={e=>setStatusForm({...statusForm,status:e.target.value})}>{statuses.map(x=><option key={x} value={x}>{pretty(x)}</option>)}</select><button className="small-primary" onClick={()=>updateStatus(s.id)}>Update</button></div>:<Link className="text-link" to={`/track?number=${s.trackingNumber}`}>Track</Link>}</td></tr>)}</tbody></table></div></section>
    {modal&&<div className="modal-backdrop"><form className="modal" onSubmit={create}><div className="modal-head"><div><h2>Create shipment</h2><p className="muted">Enter the parcel and delivery details.</p></div><button type="button" className="icon-button" onClick={()=>setModal(false)}>×</button></div><div className="form-grid"><label>Product name<input required value={form.productName} onChange={e=>setForm({...form,productName:e.target.value})}/></label><label>Customer (optional)<select value={form.customerId} onChange={e=>setForm({...form,customerId:e.target.value})}><option value="">Not linked to account</option>{customers.map(c=><option key={c.id} value={c.id}>{c.name} ({c.email})</option>)}</select></label><label>Sender name<input required value={form.senderName} onChange={e=>setForm({...form,senderName:e.target.value})}/></label><label>Sender phone<input value={form.senderPhone} onChange={e=>setForm({...form,senderPhone:e.target.value})}/></label><label>Receiver name<input required value={form.receiverName} onChange={e=>setForm({...form,receiverName:e.target.value})}/></label><label>Receiver phone<input value={form.receiverPhone} onChange={e=>setForm({...form,receiverPhone:e.target.value})}/></label><label>Origin address<input required value={form.originAddress} onChange={e=>setForm({...form,originAddress:e.target.value})}/></label><label>Destination address<input required value={form.destinationAddress} onChange={e=>setForm({...form,destinationAddress:e.target.value})}/></label></div><div className="modal-actions"><button type="button" className="secondary" onClick={()=>setModal(false)}>Cancel</button><button className="primary">Save shipment</button></div></form></div>}
  </div>
}

function Agents({user}) {
  const [agents,setAgents]=useState([])
  const [form,setForm]=useState({name:'',email:'',password:'Agent@123',phone:''})
  const [message,setMessage]=useState('')
  const [error,setError]=useState('')
  const load=()=>api.get('/admin/agents').then(r=>setAgents(r.data)).catch(e=>setError(e.response?.data?.message||'Unable to load agents'))
  useEffect(()=>{load()},[])
  const submit=async e=>{e.preventDefault();setError('');setMessage('');try{await api.post('/admin/agents',form);setMessage('Agent account created');setForm({name:'',email:'',password:'Agent@123',phone:''});load()}catch(e){setError(e.response?.data?.message||'Could not create agent')}}
  return <div className="page"><PageHeader title="Delivery agents" subtitle="Create and manage your delivery team."/><div className="two-col"><section className="panel"><div className="panel-head"><div><h3>Add delivery agent</h3><p className="muted">Create an agent login account.</p></div></div>{message&&<div className="alert success">{message}</div>}{error&&<div className="alert error">{error}</div>}<form className="stack-form" onSubmit={submit}><label>Full name<input required value={form.name} onChange={e=>setForm({...form,name:e.target.value})}/></label><label>Email<input type="email" required value={form.email} onChange={e=>setForm({...form,email:e.target.value})}/></label><label>Phone<input value={form.phone} onChange={e=>setForm({...form,phone:e.target.value})}/></label><label>Temporary password<input minLength="6" required value={form.password} onChange={e=>setForm({...form,password:e.target.value})}/></label><button className="primary">Create agent</button></form></section><section className="panel"><div className="panel-head"><div><h3>Delivery team</h3><p className="muted">{agents.length} registered agents</p></div></div>{agents.map(a=><div className="agent-row" key={a.id}><div className="avatar">{a.name[0]}</div><div><b>{a.name}</b><small>{a.email} · {a.phone||'No phone'}</small></div></div>)}{!agents.length&&<div className="empty">No delivery agents yet.</div>}</section></div></div>
}

function TrackPage() {
  const params=new URLSearchParams(window.location.search)
  const [number,setNumber]=useState(params.get('number')||'')
  const [data,setData]=useState(null)
  const [error,setError]=useState('')
  const [busy,setBusy]=useState(false)
  const search=async e=>{e?.preventDefault();setBusy(true);setError('');setData(null);try{const r=await api.get(`/tracking/${number.trim()}`);setData(r.data)}catch(err){setError(err.response?.data?.message||'Tracking number not found')}finally{setBusy(false)}}
  useEffect(()=>{if(params.get('number'))search()},[])
  return <div className="track-page"><header className="track-nav"><Link to="/login" className="brand"><div className="brand-icon"><Package/></div><b>LogiTrack</b></Link><Link to="/login" className="text-link">Sign in →</Link></header><div className="track-hero"><span className="eyebrow">SHIPMENT VISIBILITY</span><h1>Where is your<br/><em>parcel right now?</em></h1><p>Enter your tracking number to see the latest delivery progress.</p><form className="track-search" onSubmit={search}><Search/><input placeholder="Enter tracking number (e.g. LT...)" value={number} onChange={e=>setNumber(e.target.value)} required/><button className="primary" disabled={busy}>{busy?'Searching...':'Track parcel'}</button></form>{error&&<div className="alert error">{error}</div>}</div>{data&&<div className="track-result"><div className="result-top"><div><span className="eyebrow">TRACKING NUMBER</span><h2>{data.trackingNumber}</h2><p className="muted">{data.productName}</p></div><Status status={data.status}/></div><div className="route-box"><div><MapPin size={18}/><small>FROM</small><b>{data.originAddress}</b></div><div className="route-line"></div><div><MapPin size={18}/><small>TO</small><b>{data.destinationAddress}</b></div></div><h3>Tracking history</h3><div className="history-list">{data.history?.map((h,i)=><div className="history-item" key={i}><div className="history-dot"><CheckCircle2 size={17}/></div><div><b>{pretty(h.status)}</b><p>{h.location||'Location not provided'} {h.note?`· ${h.note}`:''}</p><small>{moneyDate(h.updatedAt)}</small></div></div>)}</div></div>}<footer className="track-footer">LogiTrack · Shipment tracking made simple</footer></div>
}

export default App
