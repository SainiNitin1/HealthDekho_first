import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

export default function Header() {
  const { current, signOut } = useAuth();
  return (
    <header className="topbar">
      <Link to="/dashboard" className="brand">
        HealthDekho <span>Insurance</span>
      </Link>
      <div className="topbar-right">
        <span className="muted">{current?.fullName}</span>
        <button type="button" className="button ghost" onClick={signOut}>
          Sign out
        </button>
      </div>
    </header>
  );
}
