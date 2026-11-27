import { Link, useLocation, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { Badge, ErrorNote, Loading, Note } from '../components/Feedback';
import Schedule from '../components/Schedule';
import { formatDate, formatMoney, frequencyLabel, typeLabel } from '../format';
import { useLoad } from '../useLoad';

export default function PolicyPage() {
  const { policyNumber } = useParams();
  const location = useLocation();
  // Straight after registration the saved policy is passed along, so it shows without another request.
  const registered = location.state?.registered ?? null;
  const { loading, data, error, reload } = useLoad(
    () => (registered ? Promise.resolve(registered) : api.policy(policyNumber)),
    [policyNumber],
  );

  return (
    <>
      <p>
        <Link to="/dashboard">← Back to dashboard</Link>
      </p>
      {loading && <Loading label="Loading policy…" />}
      <ErrorNote message={error} onRetry={reload} />
      {data && (
        <>
          {registered && (
            <Note kind="success">
              <strong>Registration successful.</strong> Your Policy Identifier is <strong>{data.policy.policyNumber}</strong>.
              Your premium schedule is below.
            </Note>
          )}
          <section className="card">
            <div className="product-head">
              <h1>{data.policy.policyName}</h1>
              <Badge tone="good">{data.policy.status}</Badge>
            </div>
            <dl className="facts">
              <div>
                <dt>Policy Identifier</dt>
                <dd>{data.policy.policyNumber}</dd>
              </div>
              <div>
                <dt>Type</dt>
                <dd>{typeLabel(data.policy.policyType)}</dd>
              </div>
              <div>
                <dt>Start date</dt>
                <dd>{formatDate(data.policy.startDate)}</dd>
              </div>
              <div>
                <dt>Maturity date</dt>
                <dd>{formatDate(data.policy.maturityDate)}</dd>
              </div>
              <div>
                <dt>Premium</dt>
                <dd>
                  {formatMoney(data.policy.premiumAmount)} · {frequencyLabel(data.policy.premiumFrequency)}
                </dd>
              </div>
              <div>
                <dt>Sum insured</dt>
                <dd>{formatMoney(data.policy.sumInsured)}</dd>
              </div>
              <div>
                <dt>Total premium payable</dt>
                <dd>{formatMoney(data.policy.totalPremiumPayable)}</dd>
              </div>
            </dl>
          </section>
          <section className="card">
            <h2>Premium schedule</h2>
            <Schedule installments={data.installments} />
          </section>
        </>
      )}
    </>
  );
}
