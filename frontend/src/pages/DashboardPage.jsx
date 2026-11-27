import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { Badge, ErrorNote, Loading, Note } from '../components/Feedback';
import RecommendationPanel from '../components/RecommendationPanel';
import { formatDate, formatMoney, frequencyLabel, termLabel, typeLabel } from '../format';
import { useLoad } from '../useLoad';

const STATUS_TONE = { ACTIVE: 'good', LAPSED: 'warn', MATURED: 'neutral', CANCELLED: 'bad' };

function MyPolicies() {
  const { loading, data, error, reload } = useLoad(api.myPolicies);
  return (
    <section className="card">
      <h2>My Insurance Policies</h2>
      {loading && <Loading label="Loading your policies…" />}
      <ErrorNote message={error} onRetry={reload} />
      {data && data.length === 0 && <Note>No registered insurance policies found</Note>}
      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Policy Identifier</th>
                <th>Policy Name</th>
                <th>Policy Type</th>
                <th>Policy Term</th>
                <th>Policy Start Date</th>
                <th>Policy Maturity Date</th>
                <th>Premium Frequency</th>
                <th className="num">Premium Amount</th>
                <th className="num">Sum Insured</th>
                <th>Policy Status</th>
              </tr>
            </thead>
            <tbody>
              {data.map((policy) => (
                <tr key={policy.policyNumber}>
                  <td>
                    <Link to={`/policies/${policy.policyNumber}`}>{policy.policyNumber}</Link>
                  </td>
                  <td>{policy.policyName}</td>
                  <td>{typeLabel(policy.policyType)}</td>
                  <td>{termLabel(policy.termMonths)}</td>
                  <td>{formatDate(policy.startDate)}</td>
                  <td>{formatDate(policy.maturityDate)}</td>
                  <td>{frequencyLabel(policy.premiumFrequency)}</td>
                  <td className="num">{formatMoney(policy.premiumAmount)}</td>
                  <td className="num">{formatMoney(policy.sumInsured)}</td>
                  <td>
                    <Badge tone={STATUS_TONE[policy.status]}>{policy.status}</Badge>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

function AvailableProducts() {
  const { loading, data, error, reload } = useLoad(api.availableProducts);
  return (
    <section className="card">
      <h2>Available Insurance Products</h2>
      {loading && <Loading label="Loading products…" />}
      <ErrorNote message={error} onRetry={reload} />
      {data && data.length === 0 && <Note>No other insurance products are available for registration.</Note>}
      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Product Code</th>
                <th>Policy Name</th>
                <th>Policy Type</th>
                <th>Policy Term</th>
                <th className="num">Sum Insured</th>
                <th>Premium Frequency</th>
                <th className="num">Premium Amount</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {data.map((product) => (
                <tr key={product.productCode}>
                  <td>{product.productCode}</td>
                  <td>{product.policyName}</td>
                  <td>{typeLabel(product.policyType)}</td>
                  <td>{termLabel(product.termMonths)}</td>
                  <td className="num">{formatMoney(product.sumInsured)}</td>
                  <td>{frequencyLabel(product.premiumFrequency)}</td>
                  <td className="num">{formatMoney(product.premiumAmount)}</td>
                  <td>
                    <Link className="button small primary" to={`/register/${product.productCode}`}>
                      Register
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

export default function DashboardPage() {
  const { loading, data: customer, error, reload } = useLoad(api.me);
  return (
    <>
      {loading && <Loading label="Loading your dashboard…" />}
      <ErrorNote message={error} onRetry={reload} />
      {customer && (
        <>
          <h1>Customer Dashboard</h1>
          <p className="muted">Welcome, {customer.fullName}</p>
          <MyPolicies />
          <AvailableProducts />
          <RecommendationPanel customer={customer} />
        </>
      )}
    </>
  );
}
