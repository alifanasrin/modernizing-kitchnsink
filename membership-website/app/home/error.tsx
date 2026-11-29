'use client';

import MemberShell from '../components/MemberShell';

export default function HomeError({ reset }: { error: Error; reset: () => void }) {
  return (
    <MemberShell>
      <p role="alert" className="notice notice-error">Could not load your home page. Please try again.</p>
      <div>
        <button className="btn-primary hero-btn" onClick={reset}>Retry</button>
      </div>
    </MemberShell>
  );
}
