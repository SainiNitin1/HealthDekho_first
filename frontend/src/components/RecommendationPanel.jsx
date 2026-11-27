import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import { formatMoney, frequencyLabel, termLabel, typeLabel } from '../format';
import { Badge, ErrorNote, Loading, Note } from './Feedback';

const SUITABILITY_TONE = { HIGH: 'good', MEDIUM: 'warn', LOW: 'neutral' };

export default function RecommendationPanel({ customer }) {
  const [form, setForm] = useState({
    dateOfBirth: customer.dateOfBirth,
    insuranceGoals: '',
    preferredTermMonths: '',
    preferredPolicyType: '',
  });
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});

  const update = (field) => (event) => setForm((previous) => ({ ...previous, [field]: event.target.value }));
  const nothingGiven = !form.insuranceGoals.trim() && !form.preferredTermMonths && !form.preferredPolicyType;

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    setResult(null);
    try {
      const response = await api.recommend({
        dateOfBirth: form.dateOfBirth || null,
        insuranceGoals: form.insuranceGoals.trim() || null,
        preferredTermMonths: form.preferredTermMonths ? Number(form.preferredTermMonths) : null,
        preferredPolicyType: form.preferredPolicyType || null,
      });
      setResult(response);
    } catch (failure) {
      const fields = failure.response?.data?.fieldErrors ?? [];
      setFieldErrors(Object.fromEntries(fields.map((f) => [f.field, f.message])));
      setError(errorMessage(failure, 'AI recommendations are unavailable right now. Please try again in a moment.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card">
      <h2>AI Insurance Recommendation</h2>

      <form className="rec-form" onSubmit={submit} noValidate>
        <label>
          Date of Birth
          <input type="date" value={form.dateOfBirth ?? ''} onChange={update('dateOfBirth')} />
          {fieldErrors.dateOfBirth && <small className="field-error">{fieldErrors.dateOfBirth}</small>}
        </label>
        <label>
          Insurance Type
          <select value={form.preferredPolicyType} onChange={update('preferredPolicyType')}>
            <option value="">No preference</option>
            <option value="LIFE">Life</option>
            <option value="HEALTH">Health</option>
            <option value="MOTOR">Motor</option>
          </select>
        </label>
        <label>
          Preferred Policy Term (months)
          <input
            type="number"
            min="1"
            max="600"
            inputMode="numeric"
            placeholder="e.g. 120"
            value={form.preferredTermMonths}
            onChange={update('preferredTermMonths')}
          />
          {fieldErrors.preferredTermMonths && (
            <small className="field-error">{fieldErrors.preferredTermMonths}</small>
          )}
        </label>
        <label className="wide">
          Insurance Goals or Preferences
          <textarea
            rows="2"
            maxLength="500"
            placeholder="e.g. Protect my family's income and save for my child's education"
            value={form.insuranceGoals}
            onChange={update('insuranceGoals')}
          />
          {fieldErrors.insuranceGoals && <small className="field-error">{fieldErrors.insuranceGoals}</small>}
        </label>
        <div className="wide form-actions">
          <button type="submit" className="button primary" disabled={busy || nothingGiven}>
            {busy ? 'Getting recommendations…' : 'Get AI Recommendations'}
          </button>
          {nothingGiven && <span className="muted">Add a goal, a term or a policy type to begin.</span>}
        </div>
      </form>

      {busy && <Loading label="Our advisor is reviewing the products for you. This can take a few seconds…" />}
      <ErrorNote message={error} />

      {!busy && result && (
        <div className="rec-results">
          <h3>Recommended Insurance Products</h3>
          {result.notice && <Note kind="info">{result.notice}</Note>}
          {result.recommendations.length > 0 && (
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
                    <th>Recommendation Reason</th>
                    <th>Suitability</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {result.recommendations.map((item) => (
                    <tr key={item.recommendationItemId}>
                      <td>{item.product.productCode}</td>
                      <td>{item.product.policyName}</td>
                      <td>{typeLabel(item.product.policyType)}</td>
                      <td>{termLabel(item.product.termMonths)}</td>
                      <td className="num">{formatMoney(item.product.sumInsured)}</td>
                      <td>{frequencyLabel(item.product.premiumFrequency)}</td>
                      <td className="num">{formatMoney(item.product.premiumAmount)}</td>
                      <td className="reason">{item.reason}</td>
                      <td>
                        <Badge tone={SUITABILITY_TONE[item.suitability]}>{item.suitability}</Badge>
                      </td>
                      <td>
                        <Link
                          className="button small primary"
                          to={`/register/${item.product.productCode}?rec=${item.recommendationItemId}`}
                        >
                          Register
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
