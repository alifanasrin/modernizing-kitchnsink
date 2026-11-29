import type { Metadata } from 'next';
import MemberShell from '../components/MemberShell';

export const metadata: Metadata = { title: 'Member not found' };

// Shown when GET /members/me answers 404: the user signed in but has no member record.
export default function HomeNotFound() {
  return (
    <MemberShell>
      <p className="hero-kicker">Error 404</p>
      <h1>404 – Member not found</h1>
      <p className="hero-sub">We couldn&apos;t find a member profile for your account. Please contact the administrator.</p>
    </MemberShell>
  );
}
