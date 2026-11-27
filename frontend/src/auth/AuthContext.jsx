import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, session, setUnauthorizedHandler } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [current, setCurrent] = useState(() => session.read());

  const signOut = useCallback(() => {
    session.clear();
    setCurrent(null);
  }, []);

  const signIn = useCallback(async (email, password) => {
    const result = await api.login(email, password);
    session.write(result);
    setCurrent(result);
  }, []);

  // An expired or rejected token anywhere in the app sends the customer back to sign-in.
  useEffect(() => {
    setUnauthorizedHandler(signOut);
  }, [signOut]);

  const value = useMemo(() => ({ current, signIn, signOut }), [current, signIn, signOut]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
