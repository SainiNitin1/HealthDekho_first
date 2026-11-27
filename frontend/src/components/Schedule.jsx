import { useState } from 'react';
import { formatDate, formatMoney } from '../format';
import { Badge } from './Feedback';

const TONE = { PAID: 'good', PARTIALLY_PAID: 'warn', PENDING: 'neutral', OVERDUE: 'bad' };
const PREVIEW_ROWS = 12;

export default function Schedule({ installments }) {
  const [showAll, setShowAll] = useState(false);
  const rows = showAll ? installments : installments.slice(0, PREVIEW_ROWS);
  return (
    <>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Due date</th>
              <th>Grace period ends</th>
              <th className="num">Amount</th>
              <th className="num">Paid</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.installmentNumber}>
                <td>{row.installmentNumber}</td>
                <td>{formatDate(row.dueDate)}</td>
                <td>{formatDate(row.gracePeriodEndDate)}</td>
                <td className="num">{formatMoney(row.scheduledAmount)}</td>
                <td className="num">{formatMoney(row.paidAmount)}</td>
                <td>
                  <Badge tone={TONE[row.paymentStatus]}>{row.paymentStatus.replace('_', ' ')}</Badge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {installments.length > PREVIEW_ROWS && (
        <button type="button" className="button ghost" onClick={() => setShowAll((value) => !value)}>
          {showAll ? 'Show fewer' : `Show all ${installments.length} installments`}
        </button>
      )}
    </>
  );
}
