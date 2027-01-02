import { useEffect, useState } from 'react'
import { thisMonth, time, useLoad } from './ui'

export function Clock() {
  const [now, setNow] = useState(new Date())
  useEffect(() => {
    const id = setInterval(() => setNow(new Date()), 1000)
    return () => clearInterval(id)
  }, [])
  return (
    <div className="clock">
      <strong>{now.toLocaleTimeString('en-IN')}</strong>
      <span>{now.toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'long' })}</span>
    </div>
  )
}

const Stat = ({ label, value, tone }) => (
  <div className={`stat ${tone}`}><span>{label}</span><strong>{value}</strong></div>
)

export function Dashboard({ role, go }) {
  const month = thisMonth()
  const team = role !== 'EMPLOYEE'
  const own = role !== 'ADMIN'
  const [report, reportError] = useLoad(team ? `/api/attendance/report?month=${month}` : null)
  const [pending, pendingError] = useLoad(team ? '/api/leaves/pending' : null)
  const [mine, mineError] = useLoad(own ? `/api/attendance/me?month=${month}` : null)
  const [leaves, leaveError] = useLoad(own ? '/api/leaves/me' : null)
  const error = reportError || pendingError || mineError || leaveError
  const people = report || []
  const days = people.reduce((sum, p) => sum + Number(p.daysPresent), 0)
  const max = Math.max(1, ...people.map((p) => Number(p.daysPresent)))
  const today = (mine || []).find((a) => a.date === new Date().toLocaleDateString('en-CA'))
  const hour = new Date().getHours()
  const show = (data, value) => (data ? value : '…')

  return (<>
    <section className="banner">
      <div>
        <h2>{hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening'}</h2>
        <p>Here is your workplace at a glance.</p>
        <button onClick={() => go('Attendance')}>Open attendance</button>
        <button onClick={() => go('Leave')}>Manage leave</button>
      </div>
      <Clock />
    </section>
    {error && <p className="error">{error}</p>}
    <div className="stats">
      {team && <>
        <Stat tone="a" label="Employees in report" value={show(report, people.length)} />
        <Stat tone="b" label="Days present this month" value={show(report, days)} />
        <Stat tone="c" label="Leave requests waiting" value={show(pending, pending?.length)} />
      </>}
      {own && <>
        <Stat tone="a" label="My days present" value={show(mine, mine?.length)} />
        <Stat tone="b" label="Checked in today" value={show(mine, today ? time(today.checkIn) : 'Not yet')} />
        <Stat tone="c" label="My leave requests" value={show(leaves, leaves?.length)} />
      </>}
    </div>
    {team && <div className="panel">
      <h3>Attendance this month</h3>
      {people.length === 0 && <p className="note">Add employees and record attendance to see this chart.</p>}
      {people.slice(0, 10).map((p) => (
        <div className="bar" key={p.employeeCode}>
          <span>{p.name}</span>
          <i><b style={{ width: `${(Number(p.daysPresent) / max) * 100}%` }} /></i>
          <em>{p.daysPresent}</em>
        </div>
      ))}
    </div>}
  </>)
}
