import type { Metadata } from 'next';
import { cookies } from 'next/headers';
import Link from 'next/link';
import { logger } from '@/lib/logger';
import { notFound, redirect } from 'next/navigation';
import MemberShell from '../components/MemberShell';
import ForbiddenView from '../components/ForbiddenView';
import { ACCESS_COOKIE } from '@/lib/oauth';
import { ForbiddenError, MemberNotFoundError, ServerError, SessionExpiredError, fetchMyFirstName } from '@/lib/profile';
import { reauthTarget } from '@/lib/session';

export const metadata: Metadata = { title: 'Home', description: 'Your Backpack home.' };

// Landing page after sign-in.
export default async function HomePage({ searchParams }: { searchParams: Promise<{ _r?: string }> }) {
  const sp = await searchParams;
  const token = (await cookies()).get(ACCESS_COOKIE)?.value;
  if (!token) {
    logger.info('home: no access token, re-authenticating');
    redirect(reauthTarget('/home', sp._r === '1'));
  }

  // After sign-in, load the member's own record. No record (404) -> 404 page telling them to contact the administrator.
  let firstName: string | null = null;
  try {
    firstName = await fetchMyFirstName(token);
  } catch (e) {
    if (e instanceof MemberNotFoundError) {
      logger.warn('home: no member record for signed-in user');
      notFound();
    }
    if (e instanceof SessionExpiredError) {
      logger.info('home: token rejected, re-authenticating');
      redirect(reauthTarget('/home', sp._r === '1'));
    }
    if (e instanceof ForbiddenError) {
      logger.warn('home: forbidden');
      return <ForbiddenView />;
    }
    if (e instanceof ServerError) {
      logger.error('home: member service error');
      return (
        <MemberShell>
          <p className="hero-kicker">Error</p>
          <h1>Bad request</h1>
          <p className="hero-sub">Something went wrong while loading your profile. Please try again later.</p>
          <p>
            <Link href="/home" className="btn-secondary hero-btn">
              Retry
            </Link>
          </p>
        </MemberShell>
      );
    }
    throw e;
  }

  return (
    <MemberShell>
      <p className="hero-kicker">Member lounge</p>
      <h1>{firstName ? `Hello, ${firstName}!` : 'Hello, traveller!'}</h1>
      <p className="hero-sub">Welcome back to Backpack. Your next adventure starts here.</p>
      <div className="home-grid">
        <Link href="/members" className="home-tile">
          <span className="home-tile-title">Meet the members</span>
          <span className="home-tile-text">See who else is part of the Backpack community.</span>
          <span className="home-tile-go" aria-hidden="true">→</span>
        </Link>
      </div>
    </MemberShell>
  );
}
