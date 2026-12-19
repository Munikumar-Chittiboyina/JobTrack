export function StatCard({ label, value, hint, hintPositive = false, icon: Icon, tone = 'blue' }) {
  return (
    <article className="stat-card">
      <div className="stat-card-top">
        <span className="stat-label">{label}</span>
        <div className={`stat-icon ${tone}`}>
          <Icon size={20} />
        </div>
      </div>

      <div className="stat-value-row">
        <span className="stat-value">{value}</span>
        {hint && (
          <span className={`stat-hint ${hintPositive ? 'positive' : ''}`}>{hint}</span>
        )}
      </div>
    </article>
  );
}
