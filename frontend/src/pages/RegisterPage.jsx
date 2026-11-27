import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import { ErrorNote, Loading, Note } from '../components/Feedback';
import { formatDate, formatMoney, frequencyLabel, termLabel, todayIso, typeLabel } from '../format';

export default function RegisterPage() {
  const { productCode } = useParams();
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const recommendationItemId = Number(search.get('rec')) || null;

  const [startDate, setStartDate] = useState(todayIso());
  const [preview, setPreview] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState(null);
  const [attempt, setAttempt] = useState(0);

  // Every change of start date asks the server to recalculate: the browser never does the maths itself.
  useEffect(() => {
    if (!startDate) {
      return undefined;
    }
    let cancelled = false;
    setLoading(true);
    setLoadError(null);
    api
      .registrationPreview(productCode, startDate)
      .then((data) => !cancelled && setPreview(data))
      .catch((failure) => !cancelled && setLoadError(errorMessage(failure, 'Could not load this product.')))
      .finally(() => !cancelled && setLoading(false));
    return () => {
      cancelled = true;
    };
  }, [productCode, startDate, attempt]);

  async function submit(event) {
    event.preventDefault();
    setSubmitting(true);
    setSubmitError(null);
    try {
      const registered = await api.registerPolicy({ productCode, startDate, recommendationItemId });
      navigate(`/policies/${registered.policy.policyNumber}`, { state: { registered } });
    } catch (failure) {
      setSubmitError(errorMessage(failure, 'Registration failed. Nothing was saved; please try again.'));
      setSubmitting(false);
    }
  }

  const canSubmit = preview?.eligible && !loading && !submitting && Boolean(startDate);

  return (
    <>
      <p>
        <Link to="/dashboard">← Back to dashboard</Link>
      </p>
      <h1>Insurance Policy Registration</h1>
      {!preview && loading && <Loading label="Preparing your registration form…" />}
      {!preview && <ErrorNote message={loadError} onRetry={() => setAttempt((n) => n + 1)} />}

      {preview && (
        <form className="card" onSubmit={submit} noValidate>
          <h2>Policy Registration Form</h2>
          <div className="form-grid">
            <label>
              Customer Name
              <input value={preview.customer.fullName} readOnly />
            </label>
            <label>
              Date of Birth
              <input value={formatDate(preview.customer.dateOfBirth)} readOnly />
            </label>
            <label>
              Contact Information
              <input value={[preview.customer.phone, preview.customer.email].filter(Boolean).join(" / ")} readOnly />
            </label>
            <label>
              Policy Type
              <input value={typeLabel(preview.product.policyType)} readOnly />
            </label>
            <label>
              Policy Name
              <input value={preview.product.policyName} readOnly />
            </label>
            <label>
              Policy Term
              <input value={termLabel(preview.product.termMonths)} readOnly />
            </label>
            <label>
              Policy Start Date
              <input
                type="date"
                min={todayIso()}
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                required
              />
            </label>
            <label>
              Policy Maturity Date
              <input value={loading ? "Calculating…" : formatDate(preview.maturityDate)} readOnly />
            </label>
            <label>
              Premium Payment Frequency
              <input value={frequencyLabel(preview.product.premiumFrequency)} readOnly />
            </label>
            <label>
              Premium Amount
              <input value={formatMoney(preview.product.premiumAmount)} readOnly />
            </label>
            <label>
              Sum Insured
              <input value={formatMoney(preview.product.sumInsured)} readOnly />
            </label>
            <label>
              Total Premium Payable
              <input value={loading ? "Calculating…" : formatMoney(preview.totalPremiumPayable)} readOnly />
            </label>
          </div>
          {!startDate && <Note kind="warn">Policy Start Date is mandatory.</Note>}

          <ErrorNote message={loadError} onRetry={() => setAttempt((n) => n + 1)} />
          {!loading &&
            preview.issues.map((issue) => (
              <Note key={issue.code} kind="warn">
                {issue.message}
              </Note>
            ))}
          <ErrorNote message={submitError} />

          <div className="form-actions">
            <button type="submit" className="button primary" disabled={!canSubmit}>
              {submitting ? 'Registering…' : 'Register Policy'}
            </button>
            <Link className="button ghost" to="/dashboard">
              Cancel
            </Link>
          </div>
        </form>
      )}
    </>
  );
}
