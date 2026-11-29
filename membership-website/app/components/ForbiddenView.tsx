import MemberShell from './MemberShell';

export default function ForbiddenView() {
  return (
    <MemberShell>
      <p className="hero-kicker">Error 403</p>
      <h1>403 – Forbidden</h1>
      <p className="hero-sub">You don&apos;t have permission to view this page. Please contact the administrator.</p>
    </MemberShell>
  );
}
