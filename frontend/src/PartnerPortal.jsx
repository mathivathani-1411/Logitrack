import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import {
  ArrowLeft, Bell, CalendarDays, Check, CheckCircle2, ChevronLeft, ChevronRight,
  ClipboardCheck, Clock3, Download, FileCheck2, ImagePlus, MapPin, Package,
  RefreshCw, Search, ShieldCheck, Signature, Truck, UserRound, X
} from 'lucide-react'
import api from './api'
import './partner-portal.css'

const pretty = value => (value || '').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase())
const dateTime = value => value ? new Date(value).toLocaleString() : '—'
const dateOnly = value => value ? new Date(value).toLocaleDateString() : '—'
const statusClass = status => status === 'DELIVERED' ? 'green' : status === 'FAILED_DELIVERY' || status === 'CANCELLED' ? 'red' : ['IN_TRANSIT', 'OUT_FOR_DELIVERY'].includes(status) ? 'blue' : 'amber'
const messageFor = (error, fallback) => error.response?.data?.message || fallback

function StatusBadge({ status }) {
  return <span className={`status ${statusClass(status)}`}>{pretty(status)}</span>
}

function PageTitle({ eyebrow = 'PARTNER WORKSPACE', title, subtitle, action }) {
  return <div className="pp-page-title"><div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p>{subtitle}</p></div>{action}</div>
}

function Feedback({ error, message }) {
  return <>{error && <div className="alert error" role="alert">{error}</div>}{message && <div className="alert success" role="status">{message}</div>}</>
}

function Loading({ label = 'Loading partner data…' }) {
  return <div className="pp-loading"><RefreshCw size={17} className="pp-spin"/>{label}</div>
}

function Empty({ title, children }) {
  return <div className="pp-empty"><Package size={28}/><b>{title}</b><span>{children}</span></div>
}

function Panel({ title, subtitle, action, children, className = '' }) {
  return <section className={`pp-panel ${className}`}><div className="pp-panel-head"><div><h2>{title}</h2>{subtitle && <p>{subtitle}</p>}</div>{action}</div>{children}</section>
}

export default function PartnerPortal({ user, onUserUpdate }) {
  const location = useLocation()
  const [unread, setUnread] = useState(0)
  const [topError, setTopError] = useState('')
  const page = location.pathname.replace(/^\/partner\/?/, '') || 'dashboard'

  useEffect(() => {
    api.get('/partner/dashboard').then(response => setUnread(response.data.unreadNotifications || 0))
      .catch(error => setTopError(messageFor(error, 'Could not load partner notifications')))
  }, [location.pathname])

  return <div className="pp-shell">
    <header className="pp-topbar">
      <div className="pp-topbar-title"><span>Partner workspace</span><small>Logistics operations</small></div>
      <div className="pp-topbar-actions">
        <Link className="pp-notification-button" to="/partner/notifications" aria-label={`${unread} unread notifications`}>
          <Bell size={18}/>{unread > 0 && <span>{unread > 99 ? '99+' : unread}</span>}
        </Link>
        <Link className="pp-profile-menu" to="/partner/profile"><div className="pp-avatar">{user.name?.[0]?.toUpperCase() || 'P'}</div><span><b>{user.name}</b><small>Delivery partner</small></span><UserRound size={17}/></Link>
      </div>
    </header>
    {topError && <div className="pp-top-error">{topError}<button onClick={()=>setTopError('')} aria-label="Dismiss error"><X size={14}/></button></div>}
    <div className="pp-content">
      {page === 'dashboard' && <PartnerDashboard user={user}/>}
      {page === 'shipments' && <MyShipments/>}
      {page === 'pickups' && <PickupManagement/>}
      {page === 'deliveries' && <DeliveryManagement/>}
      {page === 'history' && <DeliveryHistory/>}
      {page === 'notifications' && <Notifications onReadAll={()=>setUnread(0)}/>}
      {page === 'profile' && <MyProfile onUserUpdate={onUserUpdate}/>}
      {page.startsWith('shipments/') && <ShipmentDetails shipmentId={page.split('/')[1]}/>}
      {!['dashboard','shipments','pickups','deliveries','history','notifications','profile'].includes(page) && !page.startsWith('shipments/') && <Empty title="Page not found"><Link to="/partner/dashboard">Return to dashboard</Link></Empty>}
    </div>
  </div>
}

function PartnerDashboard({ user }) {
  const [data, setData] = useState(null)
  const [notifications, setNotifications] = useState([])
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(true)
  const load = async () => {
    setBusy(true); setError('')
    try {
      const [dashboard, notificationList] = await Promise.all([api.get('/partner/dashboard'), api.get('/partner/notifications')])
      setData(dashboard.data); setNotifications(notificationList.data.slice(0, 4))
    } catch (requestError) { setError(messageFor(requestError, 'Unable to load your dashboard')) }
    finally { setBusy(false) }
  }
  useEffect(() => { load() }, [])
  const stats = data?.statistics || {}
  const cards = [
    ['Total assigned shipments', stats.totalAssigned, Package],
    ['Pending pickups', stats.pendingPickups, Clock3],
    ['Picked up', stats.pickedUp, ClipboardCheck],
    ['In transit', stats.inTransit, Truck],
    ['Out for delivery', stats.outForDelivery, MapPin],
    ['Successfully delivered', stats.delivered, CheckCircle2],
    ['Failed deliveries', stats.failedDeliveries, X]
  ]
  return <div className="pp-page">
    <PageTitle title={`Good day, ${user.name.split(' ')[0]}`} subtitle="Your assigned work, recent activity and delivery performance." action={<button className="pp-secondary" onClick={load}><RefreshCw size={16}/> Refresh</button>}/>
    <Feedback error={error}/>
    {busy && !data ? <Loading/> : <>
      <div className="pp-stats-grid">{cards.map(([label, value, Icon], index) => <div className="pp-stat-card" key={label}><div className={`pp-stat-icon pp-tone-${index}`}><Icon size={19}/></div><span>{label}</span><strong>{value ?? 0}</strong></div>)}</div>
      <div className="pp-dashboard-grid">
        <Panel title="Recent shipment activity" subtitle="Latest updates across your assigned shipments" action={<Link className="pp-text-link" to="/partner/history">Delivery history →</Link>}>
          {data?.recentActivities?.length ? <div className="pp-activity-list">{data.recentActivities.map(event => <div className="pp-activity" key={`${event.id}-${event.updatedAt}`}><div className="pp-activity-icon"><CheckCircle2 size={17}/></div><div><b>{pretty(event.status)} · {event.trackingNumber}</b><p>{event.note || event.location || event.productName}</p><small>{dateTime(event.updatedAt)}</small></div></div>)}</div> : <Empty title="No shipment activity yet">Updates will appear here as you process deliveries.</Empty>}
        </Panel>
        <div className="pp-dashboard-side">
          <Panel title="Delivery performance" subtitle="Completed delivery outcomes">
            <div className="pp-performance"><strong>{data?.deliveryPerformance?.successRatePercent ?? 0}%</strong><span>successful delivery rate</span></div>
            <div className="pp-performance-row"><span><CheckCircle2 size={16}/> Delivered</span><b>{data?.deliveryPerformance?.completedDeliveries ?? 0}</b></div>
            <div className="pp-performance-row"><span><X size={16}/> Failed</span><b>{data?.deliveryPerformance?.failedDeliveries ?? 0}</b></div>
          </Panel>
          <Panel title="Notifications" subtitle="Recent partner updates" action={<Link className="pp-text-link" to="/partner/notifications">View all →</Link>}>
            {notifications.length ? <div className="pp-notification-list">{notifications.map(item => <Link to={item.shipmentId ? `/partner/shipments/${item.shipmentId}` : '/partner/notifications'} className={`pp-notification ${item.read ? '' : 'unread'}`} key={item.id}><span className="pp-notification-mark"><Bell size={15}/></span><span><b>{item.title}</b><small>{item.message}</small><em>{dateTime(item.createdAt)}</em></span></Link>)}</div> : <p className="pp-muted">You’re all caught up.</p>}
          </Panel>
        </div>
      </div>
    </>}
  </div>
}

function useAssignedShipments() {
  const [shipments, setShipments] = useState([])
  const [busy, setBusy] = useState(true)
  const [error, setError] = useState('')
  const load = async () => {
    setBusy(true); setError('')
    try { const response = await api.get('/shipments/assigned'); setShipments(response.data) }
    catch (requestError) { setError(messageFor(requestError, 'Could not load assigned shipments')) }
    finally { setBusy(false) }
  }
  useEffect(() => { load() }, [])
  return { shipments, setShipments, busy, error, setError, load }
}

function MyShipments() {
  const { shipments, busy, error, load } = useAssignedShipments()
  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('ALL')
  const [page, setPage] = useState(1)
  const pageSize = 10
  const filtered = useMemo(() => shipments.filter(item => {
    const text = `${item.trackingNumber} ${item.productName} ${item.receiverName} ${item.originAddress} ${item.destinationAddress}`.toLowerCase()
    return text.includes(query.toLowerCase()) && (status === 'ALL' || item.status === status)
  }), [shipments, query, status])
  const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize))
  const shown = filtered.slice((page - 1) * pageSize, page * pageSize)
  return <div className="pp-page">
    <PageTitle title="My shipments" subtitle="Search and track every shipment assigned to your account." action={<button className="pp-secondary" onClick={load}><RefreshCw size={16}/> Refresh</button>}/>
    <Feedback error={error}/>
    <Panel title="Assigned shipment queue" subtitle={`${filtered.length} matching shipment${filtered.length === 1 ? '' : 's'}`}>
      <div className="pp-toolbar"><label className="pp-search"><Search size={17}/><input placeholder="Search tracking, product, customer or address" value={query} onChange={event=>{setQuery(event.target.value);setPage(1)}}/></label><select value={status} onChange={event=>{setStatus(event.target.value);setPage(1)}} aria-label="Filter by status"><option value="ALL">All statuses</option>{['SHIPMENT_CREATED','PICKED_UP','IN_TRANSIT','OUT_FOR_DELIVERY','DELIVERED','FAILED_DELIVERY'].map(value=><option key={value} value={value}>{pretty(value)}</option>)}</select></div>
      {busy ? <Loading/> : shown.length ? <>
        <div className="pp-table-wrap"><table><thead><tr><th>Tracking ID</th><th>Product</th><th>Customer</th><th>Pickup address</th><th>Delivery address</th><th>Assigned date</th><th>Status</th><th></th></tr></thead><tbody>
          {shown.map(item=><tr key={item.id}><td className="tracking-id">{item.trackingNumber}</td><td>{item.productName}</td><td>{item.customerName || item.receiverName}</td><td className="pp-address">{item.originAddress}</td><td className="pp-address">{item.destinationAddress}</td><td>{dateOnly(item.assignedAt || item.createdAt)}</td><td><StatusBadge status={item.status}/></td><td><Link className="pp-small-link" to={`/partner/shipments/${item.id}`}>View details</Link></td></tr>)}
        </tbody></table></div>
        <Pagination page={page} totalPages={totalPages} onChange={setPage}/>
      </> : <Empty title="No matching shipments">Assigned shipments will show here when they match your search.</Empty>}
    </Panel>
  </div>
}

function Pagination({ page, totalPages, onChange }) {
  return <div className="pp-pagination"><span>Page {page} of {totalPages}</span><div><button onClick={()=>onChange(Math.max(1,page-1))} disabled={page<=1} aria-label="Previous page"><ChevronLeft size={17}/></button><button onClick={()=>onChange(Math.min(totalPages,page+1))} disabled={page>=totalPages} aria-label="Next page"><ChevronRight size={17}/></button></div></div>
}

function PickupManagement() {
  const { shipments, busy, error, load } = useAssignedShipments()
  const [selected, setSelected] = useState(null)
  const [message, setMessage] = useState('')
  const pending = shipments.filter(item => ['SHIPMENT_CREATED','ORDER_CREATED'].includes(item.status))
  const markPickedUp = async shipment => {
    if (!window.confirm(`Confirm pickup for ${shipment.trackingNumber}?`)) return
    setError(''); setMessage('')
    try {
      await api.put(`/shipments/${shipment.id}/status`, { status: 'PICKED_UP', location: shipment.originAddress, note: 'Parcel collected by delivery partner' })
      setMessage(`${shipment.trackingNumber} marked as picked up.`); setSelected(null); await load()
    } catch (requestError) { setError(messageFor(requestError, 'Unable to update pickup status')) }
  }
  return <div className="pp-page">
    <PageTitle title="Pickup management" subtitle="Review collection details and record parcel pickups."/>
    <Feedback error={error} message={message}/>
    <Panel title="Pickups required" subtitle={`${pending.length} shipment${pending.length === 1 ? '' : 's'} awaiting collection`}>
      {busy ? <Loading/> : pending.length ? <div className="pp-card-list">{pending.map(item=><article className="pp-shipment-card" key={item.id}><div className="pp-shipment-card-head"><div><span className="pp-overline">TRACKING ID</span><b className="tracking-id">{item.trackingNumber}</b></div><StatusBadge status={item.status}/></div><div className="pp-shipment-details-grid"><div><small>Product</small><b>{item.productName}</b></div><div><small>Sender</small><b>{item.senderName}</b></div><div><small>Sender phone</small><b>{item.senderPhone || 'Not provided'}</b></div><div><small>Pickup address</small><b>{item.originAddress}</b></div><div><small>Pickup date</small><b>{dateTime(item.assignedAt || item.createdAt)}</b></div></div><div className="pp-card-actions"><button className="pp-secondary" onClick={()=>setSelected(item)}>View pickup details</button><button className="pp-primary" onClick={()=>markPickedUp(item)}><Check size={16}/> Mark as picked up</button></div></article>)}</div> : <Empty title="All pickups are up to date">New pickup assignments will appear in this queue.</Empty>}
    </Panel>
    {selected && <ShipmentInfoModal shipment={selected} title="Pickup details" onClose={()=>setSelected(null)}/>}
  </div>
}

function ShipmentInfoModal({ shipment, title, onClose }) {
  return <div className="pp-modal-backdrop" role="presentation" onMouseDown={event=>event.target===event.currentTarget&&onClose()}><section className="pp-modal" role="dialog" aria-modal="true" aria-labelledby="shipment-modal-title"><div className="pp-modal-head"><div><span className="pp-overline">{shipment.trackingNumber}</span><h2 id="shipment-modal-title">{title}</h2></div><button className="pp-icon-button" onClick={onClose} aria-label="Close dialog"><X/></button></div><div className="pp-modal-grid">{[['Product',shipment.productName],['Sender',shipment.senderName],['Sender phone',shipment.senderPhone],['Receiver',shipment.receiverName],['Receiver phone',shipment.receiverPhone],['Pickup address',shipment.originAddress],['Delivery address',shipment.destinationAddress],['Assigned date',dateTime(shipment.assignedAt || shipment.createdAt)]].map(([label,value])=><div key={label}><small>{label}</small><b>{value || 'Not provided'}</b></div>)}</div></section></div>
}

function DeliveryManagement() {
  const { shipments, busy, error, load } = useAssignedShipments()
  const [message, setMessage] = useState('')
  const [proofFor, setProofFor] = useState(null)
  const [failureFor, setFailureFor] = useState(null)
  const ready = shipments.filter(item => ['PICKED_UP','IN_TRANSIT','OUT_FOR_DELIVERY'].includes(item.status))
  const updateStage = async (item, status) => {
    setError(''); setMessage('')
    try {
      await api.put(`/shipments/${item.id}/status`, { status, location: status === 'IN_TRANSIT' ? item.originAddress : item.destinationAddress, note: `Partner updated status to ${pretty(status)}` })
      setMessage(`${item.trackingNumber} updated to ${pretty(status)}.`); await load()
    } catch (requestError) { setError(messageFor(requestError, 'Unable to update shipment status')) }
  }
  const markFailed = async reason => {
    setError(''); setMessage('')
    await api.put(`/shipments/${failureFor.id}/status`, { status: 'FAILED_DELIVERY', location: failureFor.destinationAddress, failureReason: reason })
    setMessage(`${failureFor.trackingNumber} marked as delivery failed.`); setFailureFor(null); await load()
  }
  const proofSubmitted = async trackingNumber => {
    setMessage(`Proof of delivery saved for ${trackingNumber}.`); setProofFor(null); await load()
  }
  return <div className="pp-page">
    <PageTitle title="Delivery management" subtitle="Advance parcels through transit, delivery and proof-of-delivery steps." action={<button className="pp-secondary" onClick={load}><RefreshCw size={16}/> Refresh</button>}/>
    <Feedback error={error} message={message}/>
    <Panel title="Ready for delivery" subtitle={`${ready.length} active shipment${ready.length === 1 ? '' : 's'}`}>
      {busy ? <Loading/> : ready.length ? <div className="pp-table-wrap"><table><thead><tr><th>Tracking ID</th><th>Receiver</th><th>Phone</th><th>Delivery address</th><th>Status</th><th>Delivery action</th></tr></thead><tbody>{ready.map(item=><tr key={item.id}><td><Link className="tracking-id" to={`/partner/shipments/${item.id}`}>{item.trackingNumber}</Link></td><td>{item.receiverName}</td><td>{item.receiverPhone || '—'}</td><td className="pp-address">{item.destinationAddress}</td><td><StatusBadge status={item.status}/></td><td>
        {item.status === 'PICKED_UP' && <button className="pp-small-action" onClick={()=>updateStage(item,'IN_TRANSIT')}>Mark as in transit</button>}
        {item.status === 'IN_TRANSIT' && <button className="pp-small-action" onClick={()=>updateStage(item,'OUT_FOR_DELIVERY')}>Mark out for delivery</button>}
        {item.status === 'OUT_FOR_DELIVERY' && <div className="pp-inline-actions"><button className="pp-small-action" onClick={()=>setProofFor(item)}>Mark delivered</button><button className="pp-small-danger" onClick={()=>setFailureFor(item)}>Delivery failed</button></div>}
      </td></tr>)}</tbody></table></div> : <Empty title="No active deliveries">Pickups must be recorded before delivery stages appear here.</Empty>}
    </Panel>
    {proofFor && <ProofOfDeliveryModal shipment={proofFor} onClose={()=>setProofFor(null)} onSubmitted={()=>proofSubmitted(proofFor.trackingNumber)}/>}
    {failureFor && <FailureReasonModal shipment={failureFor} onClose={()=>setFailureFor(null)} onSubmit={markFailed}/>}
  </div>
}

function FailureReasonModal({ shipment, onClose, onSubmit }) {
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const submit = async event => {
    event.preventDefault()
    if (!reason.trim()) { setError('Enter the reason delivery could not be completed.'); return }
    setBusy(true); setError('')
    try { await onSubmit(reason.trim()) } catch (requestError) { setError(messageFor(requestError, 'Could not record delivery failure')) }
    finally { setBusy(false) }
  }
  return <div className="pp-modal-backdrop"><form className="pp-modal" onSubmit={submit}><div className="pp-modal-head"><div><span className="pp-overline">{shipment.trackingNumber}</span><h2>Record failed delivery</h2></div><button type="button" className="pp-icon-button" onClick={onClose}><X/></button></div><p className="pp-muted">A reason is required and will be visible in the Admin Portal.</p>{error&&<Feedback error={error}/>}<label className="pp-field">Failure reason<textarea required maxLength="500" rows="4" value={reason} onChange={event=>setReason(event.target.value)} placeholder="e.g., Receiver unavailable at the delivery address"/></label><div className="pp-modal-actions"><button type="button" className="pp-secondary" onClick={onClose}>Cancel</button><button className="pp-danger" disabled={busy}>{busy?'Saving…':'Confirm failed delivery'}</button></div></form></div>
}

function ProofOfDeliveryModal({ shipment, onClose, onSubmitted }) {
  const canvasRef = useRef(null)
  const [receiverName, setReceiverName] = useState(shipment.receiverName || '')
  const [photo, setPhoto] = useState(null)
  const [remarks, setRemarks] = useState('')
  const [drawing, setDrawing] = useState(false)
  const [hasSignature, setHasSignature] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const point = event => {
    const canvas = canvasRef.current
    const rect = canvas.getBoundingClientRect()
    return { x: (event.clientX - rect.left) * canvas.width / rect.width, y: (event.clientY - rect.top) * canvas.height / rect.height }
  }
  const startDrawing = event => {
    const canvas = canvasRef.current
    const context = canvas.getContext('2d')
    const { x, y } = point(event)
    context.beginPath(); context.moveTo(x, y); context.lineWidth = 3; context.lineCap = 'round'; context.strokeStyle = '#173f71'
    canvas.setPointerCapture(event.pointerId); setDrawing(true)
  }
  const draw = event => {
    if (!drawing) return
    const { x, y } = point(event)
    const context = canvasRef.current.getContext('2d')
    context.lineTo(x, y); context.stroke(); setHasSignature(true)
  }
  const clearSignature = () => {
    const canvas = canvasRef.current
    canvas.getContext('2d').clearRect(0, 0, canvas.width, canvas.height)
    setHasSignature(false)
  }
  const submit = async event => {
    event.preventDefault(); setError('')
    if (!receiverName.trim() || !photo || !hasSignature) { setError('Receiver name, signature and delivery photo are required.'); return }
    setBusy(true)
    try {
      const signatureBlob = await new Promise(resolve => canvasRef.current.toBlob(resolve, 'image/png'))
      if (!signatureBlob) throw new Error('Could not read the receiver signature')
      const body = new FormData()
      body.append('receiverName', receiverName.trim())
      body.append('remarks', remarks.trim())
      body.append('signature', new File([signatureBlob], 'receiver-signature.png', { type: 'image/png' }))
      body.append('photo', photo)
      const response = await api.post(`/shipments/${shipment.id}/delivery-proof`, body)
      await onSubmitted(response.data)
    } catch (requestError) { setError(requestError.response?.data?.message || requestError.message || 'Could not save proof of delivery') }
    finally { setBusy(false) }
  }
  return <div className="pp-modal-backdrop"><form className="pp-modal pp-proof-modal" onSubmit={submit}><div className="pp-modal-head"><div><span className="pp-overline">{shipment.trackingNumber}</span><h2>Proof of delivery</h2><p className="pp-muted">Delivery date and time will be recorded securely by the server.</p></div><button type="button" className="pp-icon-button" onClick={onClose} aria-label="Close proof form"><X/></button></div>
    {error&&<Feedback error={error}/>}
    <div className="pp-form-grid"><label className="pp-field">Receiver name<input required maxLength="120" value={receiverName} onChange={event=>setReceiverName(event.target.value)}/></label>
      <label className="pp-field">Delivery photo<input required type="file" accept="image/png,image/jpeg" onChange={event=>setPhoto(event.target.files?.[0] || null)}/><small>{photo?.name || 'JPEG or PNG, up to 5 MB'}</small></label>
    </div>
    <label className="pp-field pp-signature-label">Receiver signature <span>Use a finger or mouse to sign below.</span></label>
    <div className="pp-signature-wrap"><canvas ref={canvasRef} width="720" height="180" onPointerDown={startDrawing} onPointerMove={draw} onPointerUp={()=>setDrawing(false)} onPointerLeave={()=>setDrawing(false)} aria-label="Draw receiver signature"/><button type="button" className="pp-clear-signature" onClick={clearSignature}>Clear</button></div>
    <label className="pp-field">Delivery remarks<textarea rows="2" maxLength="500" value={remarks} onChange={event=>setRemarks(event.target.value)} placeholder="Optional delivery notes"/></label>
    <div className="pp-proof-secure"><ShieldCheck size={16}/> Photos and signatures are stored privately and accessible only to authorized users.</div>
    <div className="pp-modal-actions"><button type="button" className="pp-secondary" onClick={onClose}>Cancel</button><button className="pp-primary" disabled={busy}><FileCheck2 size={16}/>{busy?'Submitting…':'Submit proof and mark delivered'}</button></div>
  </form></div>
}

function DeliveryHistory() {
  const [shipments, setShipments] = useState([])
  const [busy, setBusy] = useState(true)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [page, setPage] = useState(1)
  const load = async () => {
    setBusy(true); setError('')
    try { const response=await api.get('/partner/history');setShipments(response.data) }
    catch (requestError) { setError(messageFor(requestError,'Unable to load delivery history')) }
    finally { setBusy(false) }
  }
  useEffect(() => { load() }, [])
  const rows = useMemo(() => shipments.filter(item => {
    const date = item.deliveryDate
    const searchable = `${item.trackingNumber} ${item.productName} ${item.receiverName}`.toLowerCase()
    return searchable.includes(query.toLowerCase())
      && (!fromDate || (date && date.slice(0,10) >= fromDate))
      && (!toDate || (date && date.slice(0,10) <= toDate))
  }), [shipments, query, fromDate, toDate])
  const pages = Math.max(1, Math.ceil(rows.length / 10))
  return <div className="pp-page"><PageTitle title="Delivery history" subtitle="Review completed and failed deliveries by tracking ID or date." action={<button className="pp-secondary" onClick={load}><RefreshCw size={16}/> Refresh</button>}/><Feedback error={error}/><Panel title="Completed and failed shipments" subtitle={`${rows.length} records`}>
    <div className="pp-toolbar"><label className="pp-search"><Search size={17}/><input placeholder="Search tracking, product or receiver" value={query} onChange={event=>{setQuery(event.target.value);setPage(1)}}/></label><label className="pp-date-filter"><CalendarDays size={15}/><input type="date" value={fromDate} onChange={event=>{setFromDate(event.target.value);setPage(1)}} aria-label="From date"/></label><label className="pp-date-filter"><CalendarDays size={15}/><input type="date" value={toDate} onChange={event=>{setToDate(event.target.value);setPage(1)}} aria-label="To date"/></label><button className="pp-secondary" onClick={load}><RefreshCw size={15}/> Refresh</button></div>
    {busy ? <Loading/> : rows.length ? <><div className="pp-table-wrap"><table><thead><tr><th>Tracking ID</th><th>Product</th><th>Delivery date</th><th>Final status</th><th>Receiver name</th><th>Failure reason</th></tr></thead><tbody>{rows.slice((page-1)*10,page*10).map(item=><tr key={item.id}><td><Link className="tracking-id" to={`/partner/shipments/${item.id}`}>{item.trackingNumber}</Link></td><td>{item.productName}</td><td>{dateTime(item.deliveryDate)}</td><td><StatusBadge status={item.status}/></td><td>{item.receiverName}</td><td>{item.deliveryFailureReason || '—'}</td></tr>)}</tbody></table></div><Pagination page={page} totalPages={pages} onChange={setPage}/></> : <Empty title="No completed deliveries yet">Delivered and failed shipments will appear here.</Empty>}
  </Panel></div>
}

function Notifications({ onReadAll }) {
  const [items, setItems] = useState([])
  const [busy, setBusy] = useState(true)
  const [error, setError] = useState('')
  const [filter, setFilter] = useState('ALL')
  const load = async () => {
    setBusy(true); setError('')
    try { const response = await api.get('/partner/notifications'); setItems(response.data) }
    catch (requestError) { setError(messageFor(requestError, 'Unable to load notifications')) }
    finally { setBusy(false) }
  }
  useEffect(() => { load() }, [])
  const markRead = async item => {
    try { await api.put(`/partner/notifications/${item.id}/read`); setItems(current=>current.map(row=>row.id===item.id?{...row,read:true}:row)) }
    catch (requestError) { setError(messageFor(requestError, 'Could not mark notification as read')) }
  }
  const markAll = async () => {
    try { await api.put('/partner/notifications/read-all'); setItems(current=>current.map(item=>({...item,read:true}))); onReadAll() }
    catch (requestError) { setError(messageFor(requestError, 'Could not mark notifications as read')) }
  }
  const visible = items.filter(item => filter === 'ALL' || (filter === 'UNREAD' ? !item.read : item.read))
  return <div className="pp-page"><PageTitle title="Notifications" subtitle="Assignments, pickup requests, reminders and admin announcements." action={<button className="pp-secondary" onClick={load}><RefreshCw size={16}/> Refresh</button>}/><Feedback error={error}/><Panel title="Your notifications" subtitle={`${items.filter(item=>!item.read).length} unread`} action={<button className="pp-text-button" onClick={markAll} disabled={!items.some(item=>!item.read)}>Mark all read</button>}>
    <div className="pp-filter-tabs">{[['ALL','All'],['UNREAD','Unread'],['READ','Read']].map(([value,label])=><button key={value} className={filter===value?'selected':''} onClick={()=>setFilter(value)}>{label}</button>)}</div>
    {busy ? <Loading/> : visible.length ? <div className="pp-notification-list pp-notification-page">{visible.map(item=><article className={`pp-notification ${item.read?'':'unread'}`} key={item.id}><span className="pp-notification-mark"><Bell size={17}/></span><div className="pp-notification-copy"><div><b>{item.title}</b><span className="pp-notification-type">{pretty(item.type)}</span></div><p>{item.message}</p><small>{dateTime(item.createdAt)}{item.trackingNumber?` · ${item.trackingNumber}`:''}</small>{item.shipmentId&&<Link className="pp-small-link" to={`/partner/shipments/${item.shipmentId}`}>View shipment</Link>}</div>{!item.read&&<button className="pp-mark-read" onClick={()=>markRead(item)} aria-label="Mark as read"><Check size={16}/> Mark read</button>}</article>)}</div> : <Empty title="Nothing to show">There are no notifications in this filter.</Empty>}
  </Panel></div>
}

function MyProfile({ onUserUpdate }) {
  const [profile, setProfile] = useState(null)
  const [form, setForm] = useState({ name: '', phone: '' })
  const [password, setPassword] = useState({ currentPassword: '', newPassword: '' })
  const [photo, setPhoto] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const load = async () => {
    try {
      const response = await api.get('/partner/profile'); setProfile(response.data); setForm({ name: response.data.name, phone: response.data.phone || '' })
      if (response.data.profilePhotoUrl) {
        const image = await api.get(response.data.profilePhotoUrl, { responseType: 'blob' })
        setPhoto(URL.createObjectURL(image.data))
      } else setPhoto('')
    } catch (requestError) { setError(messageFor(requestError, 'Unable to load profile')) }
  }
  useEffect(() => { load() }, [])
  useEffect(() => () => { if (photo) URL.revokeObjectURL(photo) }, [photo])
  const saveProfile = async event => {
    event.preventDefault(); setBusy(true); setError(''); setMessage('')
    try { const response = await api.put('/partner/profile', form); setProfile(current=>({...current,...response.data})); onUserUpdate({name:response.data.name}); setMessage('Profile updated') }
    catch (requestError) { setError(messageFor(requestError, 'Unable to update profile')) }
    finally { setBusy(false) }
  }
  const uploadPhoto = async event => {
    const file = event.target.files?.[0]
    if (!file) return
    const body = new FormData(); body.append('photo', file)
    setBusy(true); setError(''); setMessage('')
    try { await api.post('/partner/profile/photo', body); setMessage('Profile photo updated'); await load() }
    catch (requestError) { setError(messageFor(requestError, 'Could not upload profile photo')) }
    finally { setBusy(false) }
  }
  const changePassword = async event => {
    event.preventDefault(); setBusy(true); setError(''); setMessage('')
    try { const response=await api.put('/partner/profile/password',password);setMessage(response.data.message);setPassword({currentPassword:'',newPassword:''}) }
    catch (requestError) { setError(messageFor(requestError, 'Could not change password')) }
    finally { setBusy(false) }
  }
  if (!profile && !error) return <div className="pp-page"><Loading/></div>
  return <div className="pp-page"><PageTitle title="My profile" subtitle="Manage your partner information and account security."/><Feedback error={error} message={message}/><div className="pp-profile-grid">
    <Panel title="Partner information" subtitle="Your account identity and contact details">
      <div className="pp-profile-hero">{photo?<img src={photo} alt="Partner profile"/>:<div className="pp-profile-large-avatar">{profile?.name?.[0]?.toUpperCase()||'P'}</div>}<div><b>{profile?.name}</b><span>Partner ID · {profile?.partnerId}</span><label className="pp-upload-button"><ImagePlus size={15}/> Change photo<input type="file" accept="image/png,image/jpeg" onChange={uploadPhoto}/></label></div></div>
      <form className="pp-form-stack" onSubmit={saveProfile}><label className="pp-field">Partner name<input required maxLength="120" value={form.name} onChange={event=>setForm({...form,name:event.target.value})}/></label><label className="pp-field">Email address<input value={profile?.email || ''} disabled/></label><label className="pp-field">Phone number<input maxLength="40" value={form.phone} onChange={event=>setForm({...form,phone:event.target.value})}/></label><button className="pp-primary" disabled={busy}>Save profile</button></form>
    </Panel>
    <Panel title="Change password" subtitle="Use your current password to set a new one"><form className="pp-form-stack" onSubmit={changePassword}><label className="pp-field">Current password<input type="password" autoComplete="current-password" required value={password.currentPassword} onChange={event=>setPassword({...password,currentPassword:event.target.value})}/></label><label className="pp-field">New password<input type="password" autoComplete="new-password" minLength="8" maxLength="72" required value={password.newPassword} onChange={event=>setPassword({...password,newPassword:event.target.value})}/><small>Use at least 8 characters.</small></label><button className="pp-primary" disabled={busy}>Update password</button></form><div className="pp-security-note"><ShieldCheck size={17}/> Passwords are saved using the existing secure password encoder.</div></Panel>
  </div></div>
}

function ShipmentDetails({ shipmentId }) {
  const [shipment, setShipment] = useState(null)
  const [activity, setActivity] = useState([])
  const [proof, setProof] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(true)
  useEffect(() => {
    let active = true
    const load = async () => {
      setBusy(true); setError('')
      try {
        const [shipmentResponse, activityResponse] = await Promise.all([api.get(`/shipments/${shipmentId}`),api.get(`/shipments/${shipmentId}/activity`)])
        if (!active) return
        setShipment(shipmentResponse.data); setActivity(activityResponse.data)
        try { const result=await api.get(`/shipments/${shipmentId}/delivery-proof`);if(active)setProof(result.data) } catch (proofError) { if(proofError.response?.status!==404) throw proofError }
      } catch (requestError) { if(active)setError(messageFor(requestError,'Unable to load shipment details')) }
      finally { if(active)setBusy(false) }
    }
    load()
    return () => { active=false }
  }, [shipmentId])
  const openProofFile = async kind => {
    const tab = window.open('about:blank', '_blank')
    if (!tab) { setError('Allow pop-ups to view private proof files.'); return }
    try { const response=await api.get(`/shipments/${shipmentId}/delivery-proof/${kind}`,{responseType:'blob'});const url=URL.createObjectURL(response.data);tab.opener=null;tab.location.href=url;setTimeout(()=>URL.revokeObjectURL(url),60000) }
    catch (requestError) { tab.close(); setError(messageFor(requestError,'Unable to open proof file')) }
  }
  if (busy) return <div className="pp-page"><Loading/></div>
  if (!shipment) return <div className="pp-page"><Feedback error={error}/><Link to="/partner/shipments" className="pp-text-link"><ArrowLeft size={15}/> Back to shipments</Link></div>
  return <div className="pp-page"><div className="pp-back-row"><Link to="/partner/shipments"><ArrowLeft size={16}/> My shipments</Link><StatusBadge status={shipment.status}/></div><PageTitle title={shipment.trackingNumber} subtitle={shipment.productName}/><Feedback error={error}/>
    <div className="pp-detail-grid"><Panel title="Shipment details"><div className="pp-modal-grid">{[['Sender',shipment.senderName],['Sender phone',shipment.senderPhone],['Receiver',shipment.receiverName],['Receiver phone',shipment.receiverPhone],['Pickup address',shipment.originAddress],['Delivery address',shipment.destinationAddress],['Assigned date',dateTime(shipment.assignedAt)],['Pickup date',dateTime(shipment.pickedUpAt)],['Current status',pretty(shipment.status)],['Failure reason',shipment.deliveryFailureReason]].map(([label,value])=><div key={label}><small>{label}</small><b>{value || '—'}</b></div>)}</div></Panel>
      <Panel title="Shipment activity"><div className="pp-activity-list">{activity.map((event,index)=><div className="pp-activity" key={`${event.updatedAt}-${index}`}><div className="pp-activity-icon"><CheckCircle2 size={17}/></div><div><b>{pretty(event.status)}</b><p>{event.note || event.location || 'Status updated'}</p><small>{dateTime(event.updatedAt)} · {event.updatedBy}</small></div></div>)}</div></Panel>
    </div>
    {proof && <Panel title="Proof of delivery" subtitle={`Received by ${proof.receiverName} · ${dateTime(proof.deliveredAt)}`}><p className="pp-muted">{proof.remarks || 'No delivery remarks.'}</p><div className="pp-proof-actions"><button className="pp-secondary" onClick={()=>openProofFile('signature')}><Signature size={16}/> View signature</button><button className="pp-secondary" onClick={()=>openProofFile('photo')}><Download size={16}/> View delivery photo</button></div></Panel>}
  </div>
}
