vi.mock('server-only', () => ({}));
import { ForbiddenError, MemberNotFoundError, ServerError, SessionExpiredError, fetchMyFirstName, tokenClaims } from '@/lib/profile';

const jwt = (claims: object) => `h.${Buffer.from(JSON.stringify(claims)).toString('base64url')}.s`;
const fetchMock = vi.fn();
beforeEach(() => {
  fetchMock.mockReset();
  vi.stubGlobal('fetch', fetchMock);
});
afterEach(() => vi.unstubAllGlobals());

describe('tokenClaims', () => {
  it('decodes the payload', () => expect(tokenClaims(jwt({ sub: 'a@b.co' }))).toEqual({ sub: 'a@b.co' }));
  it.each(['', 'abc', 'a.!!!.c', 'a.bnVsbA.c'])('returns {} for garbage %j', (t) => expect(tokenClaims(t)).toEqual({}));
});

describe('fetchMyFirstName', () => {
  it('calls GET /members/me with the Bearer token and returns the first name', async () => {
    fetchMock.mockResolvedValue(new Response(JSON.stringify({ firstName: ' Asha ' })));
    expect(await fetchMyFirstName('TOKEN')).toBe('Asha');
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('http://localhost:8081/members/me');
    expect(init.headers.Authorization).toBe('Bearer TOKEN');
  });

  it('throws MemberNotFoundError on 404', async () => {
    fetchMock.mockResolvedValue(new Response('{}', { status: 404 }));
    await expect(fetchMyFirstName('T')).rejects.toBeInstanceOf(MemberNotFoundError);
  });

  it('throws SessionExpiredError on 401', async () => {
    fetchMock.mockResolvedValue(new Response('{}', { status: 401 }));
    await expect(fetchMyFirstName('T')).rejects.toBeInstanceOf(SessionExpiredError);
  });

  it('throws ForbiddenError on 403', async () => {
    fetchMock.mockResolvedValue(new Response('{}', { status: 403 }));
    await expect(fetchMyFirstName('T')).rejects.toBeInstanceOf(ForbiddenError);
  });

  it('throws ServerError on 500', async () => {
    fetchMock.mockResolvedValue(new Response('{}', { status: 500 }));
    await expect(fetchMyFirstName('T')).rejects.toBeInstanceOf(ServerError);
  });

  it('returns null when unreachable', async () => {
    fetchMock.mockRejectedValueOnce(new Error('down'));
    expect(await fetchMyFirstName('T')).toBeNull();
  });
});
