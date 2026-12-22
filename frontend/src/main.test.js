import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { renderRosterUI, isValidMatchResult, resolveHalUrl, transferCaptain } from './main.js';

describe('HATEOAS UI Contract Tests (ua.cdu.edu.fotius.fspm.valorant)', () => {
    beforeEach(() => {
        document.body.innerHTML = `
            <div id="auth-box"></div>
            <div id="user-select"></div>
            <div id="roster-header"></div>
            <div id="agents-grid"></div>
            <div id="hateoas-actions"></div>
        `;
    });

    it('GIVEN Roster response WITH _links.lock_in THEN renders Lock In button in DOM', () => {
        const mockRoster = {
            id: "r-101", mapName: "Ascent", status: "DRAFT", members: [],
            _links: { lock_in: { href: "/api/v1/rosters/r-101/lock", method: "POST" } }
        };
        renderRosterUI(mockRoster);
        const lockBtn = document.getElementById('lock-btn');
        expect(lockBtn).not.toBeNull();
        expect(lockBtn.textContent).toBe('LOCK IN ROSTER');
    });

    it("GIVEN null roster with reason 'unauthenticated' THEN shows Not Logged In prompt and pulses auth-box", () => {
        renderRosterUI(null, 'unauthenticated');
        const header = document.getElementById('roster-header');
        expect(header.textContent).toMatch(/Not Logged In/i);
        const gotoBtn = document.getElementById('goto-login-btn');
        expect(gotoBtn).not.toBeNull();
        expect(document.getElementById('auth-box').className).toMatch(/animate-pulse/);
    });

    it("GIVEN null roster with reason 'error' THEN clears any pulse and shows no login prompt", () => {
        renderRosterUI(null, 'error');
        const header = document.getElementById('roster-header');
        expect(header.innerHTML).toBe('');
        expect(document.getElementById('auth-box').className).not.toMatch(/animate-pulse/);
    });

    it('GIVEN authenticated roster THEN clears auth-box pulse left over from a prior prompt', () => {
        renderRosterUI(null, 'unauthenticated');
        expect(document.getElementById('auth-box').className).toMatch(/animate-pulse/);
        const mockRoster = {
            id: "r-101", mapName: "Ascent", status: "DRAFT", members: [],
            _links: {}
        };
        renderRosterUI(mockRoster);
        expect(document.getElementById('auth-box').className).not.toMatch(/animate-pulse/);
    });

    it('GIVEN ARCHIVED roster THEN renders UNARCHIVE ROSTER button', () => {
        const mockRoster = {
            id: "r-101", mapName: "Ascent", status: "ARCHIVED", members: [],
            _links: { unarchive: { href: "/api/v1/rosters/r-101/unarchive", method: "POST" } }
        };
        renderRosterUI(mockRoster);
        const unarchiveBtn = Array.from(document.querySelectorAll('button')).find(b => b.textContent === 'UNARCHIVE ROSTER');
        expect(unarchiveBtn).not.toBeNull();
        expect(unarchiveBtn.className).toContain('bg-blue-600');
    });

    it('GIVEN DRAFT roster THEN does NOT render UNARCHIVE ROSTER button', () => {
        const mockRoster = {
            id: "r-101", mapName: "Ascent", status: "DRAFT", members: [],
            _links: {}
        };
        renderRosterUI(mockRoster);
        const unarchiveBtn = Array.from(document.querySelectorAll('button')).find(b => b.textContent === 'UNARCHIVE ROSTER');
        expect(unarchiveBtn).toBeUndefined();
    });

    it('GIVEN empty DRAFT roster (members: []) THEN renders 5 EMPTY slot placeholders', () => {
        const mockRoster = {
            id: "r-101", mapName: "Ascent", status: "DRAFT", members: [],
            _links: { self: { href: "/api/v1/rosters/r-101", method: "GET" } }
        };
        renderRosterUI(mockRoster);
        const grid = document.getElementById('agents-grid');
        expect(grid.innerHTML).toContain('SLOT #1 EMPTY');
        expect(grid.innerHTML).toContain('SLOT #5 EMPTY');
    });

    it('GIVEN roster response with MISSING members field (malformed) THEN does not crash and renders empty slots', () => {
        const malformedRoster = {
            id: "r-101", mapName: "Ascent", status: "DRAFT",
            _links: { self: { href: "/api/v1/rosters/r-101", method: "GET" } }
        };
        expect(() => renderRosterUI(malformedRoster)).not.toThrow();
        expect(document.getElementById('agents-grid').innerHTML).toContain('SLOT #1 EMPTY');
    });
});

describe('Match submission result validation (no false success card)', () => {
    it('GIVEN a well-formed result THEN it is valid', () => {
        expect(isValidMatchResult({ matchId: 'm-1', deltaRR: 17, tierStatus: 'MAINTAINED' })).toBe(true);
    });

    it('GIVEN negative deltaRR THEN still valid', () => {
        expect(isValidMatchResult({ deltaRR: -12, tierStatus: 'DEMOTE' })).toBe(true);
    });

    it('GIVEN error body (no deltaRR/tierStatus) THEN invalid -> must NOT render green', () => {
        const errorBody = { _embedded: { errors: [{ message: 'Roster must be LOCKED' }] } };
        expect(isValidMatchResult(errorBody)).toBe(false);
    });

    it('GIVEN deltaRR missing or non-numeric THEN invalid', () => {
        expect(isValidMatchResult({ tierStatus: 'MAINTAINED' })).toBe(false);
        expect(isValidMatchResult({ deltaRR: 'not-a-number', tierStatus: 'MAINTAINED' })).toBe(false);
        expect(isValidMatchResult({ deltaRR: NaN, tierStatus: 'MAINTAINED' })).toBe(false);
    });

    it('GIVEN null/undefined body THEN invalid', () => {
        expect(isValidMatchResult(null)).toBe(false);
        expect(isValidMatchResult(undefined)).toBe(false);
        expect(isValidMatchResult({})).toBe(false);
    });
});

describe('resolveHalUrl (follow links, never rebuild routes)', () => {
    it('GIVEN an absolute cross-service href THEN used verbatim (frontend need not know the host)', () => {
        expect(resolveHalUrl('http://analytics.internal/api/v1/matches/submit'))
            .toBe('http://analytics.internal/api/v1/matches/submit');
        expect(resolveHalUrl('https://svc.gcp.example/submit'))
            .toBe('https://svc.gcp.example/submit');
    });

    it('GIVEN a service-relative href THEN prefixed with the roster service base', () => {
        const out = resolveHalUrl('/api/v1/rosters/r-101/lock');
        expect(out.endsWith('/api/v1/rosters/r-101/lock')).toBe(true);
        expect(out).not.toBe('/api/v1/rosters/r-101/lock'); // something was prefixed
    });
});

describe('Captain transfer (driven by _links.transfer_captain)', () => {
    const link = { href: '/api/v1/rosters/r-101/captain', method: 'PUT' };
    const rosterWith = (captainId, _links) => ({
        id: 'r-101', captainId, mapName: 'Ascent', status: 'DRAFT', _links,
        members: [
            { slot: 1, playerId: 'p-001', playerTag: 'ProGamer#EUW', agentKey: 'jett', roleType: captainId === 'p-001' ? 'CAPTAIN' : 'PLAYER' },
            { slot: 2, playerId: 'p-002', playerTag: 'Tactician#UA', agentKey: 'omen', roleType: captainId === 'p-002' ? 'CAPTAIN' : 'PLAYER' }
        ]
    });
    const json = (status, body) => new Response(body && JSON.stringify(body), { status });
    const message = () => document.getElementById('roster-message').textContent;

    beforeEach(() => {
        document.body.innerHTML = `
            <div id="roster-header"></div>
            <div id="agents-grid"></div>
            <div id="hateoas-actions"></div>
            <p id="roster-message"></p>
        `;
        localStorage.setItem('jwt_token', 'jwt-token-for-ProGamer#EUW');
        vi.stubGlobal('fetch', vi.fn());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
        localStorage.clear();
    });

    it('GIVEN the link THEN offers every member except the current captain', () => {
        renderRosterUI(rosterWith('p-001', { transfer_captain: link }));
        const options = [...document.getElementById('new-captain-select').options];
        expect(options.map(o => o.value)).toEqual(['p-002']);
        expect(document.getElementById('transfer-captain-btn')).not.toBeNull();
    });

    it('GIVEN no link THEN the control is not rendered', () => {
        renderRosterUI(rosterWith('p-001', {}));
        expect(document.getElementById('transfer-captain-btn')).toBeNull();
    });

    it('GIVEN the link but nobody to choose THEN the control is not rendered', () => {
        const roster = rosterWith('p-001', { transfer_captain: link });
        roster.members.pop();
        renderRosterUI(roster);
        expect(document.getElementById('transfer-captain-btn')).toBeNull();
    });

    it('WHEN the server answers 200 THEN the roster is fetched again and the control disappears', async () => {
        fetch.mockResolvedValueOnce(json(200)).mockResolvedValueOnce(json(200, rosterWith('p-002', {})));
        renderRosterUI(rosterWith('p-001', { transfer_captain: link }));

        document.getElementById('transfer-captain-btn').click();
        await vi.waitFor(() => expect(document.getElementById('transfer-captain-btn')).toBeNull());

        expect(fetch).toHaveBeenCalledTimes(2);
        const [putUrl, put] = fetch.mock.calls[0];
        expect(putUrl).toBe(resolveHalUrl(link.href));
        expect(put.method).toBe('PUT');
        expect(put.headers['X-Player-Id']).toBe('p-001');
        expect(JSON.parse(put.body)).toEqual({ newCaptainId: 'p-002' });
        const [getUrl, get] = fetch.mock.calls[1];
        expect(getUrl).toMatch(/\/api\/v1\/rosters\/r-101$/);
        expect(get.method).toBeUndefined();
        expect(message()).toBe('');
    });

    it.each([
        [400, 'SELF_CAPTAIN_TRANSFER', 'newCaptainId must differ from the current captain ID'],
        [403, 'FORBIDDEN_NOT_CAPTAIN', 'Only roster captain (p-002) can perform this action'],
        [409, 'ROSTER_NOT_IN_DRAFT', 'Cannot transfer captain when roster status is LOCKED']
    ])('WHEN the server answers %i %s THEN its message is shown and the roster is not reloaded', async (status, code, text) => {
        fetch.mockResolvedValueOnce(json(status, { code, message: text }));
        await transferCaptain(link, 'p-002');
        expect(message()).toBe(`Captain transfer failed (${status}): ${text}`);
        expect(fetch).toHaveBeenCalledTimes(1);
    });

    it('WHEN the network fails THEN the user sees a message instead of a silent failure', async () => {
        vi.spyOn(console, 'error').mockImplementation(() => {});
        fetch.mockRejectedValueOnce(new TypeError('Failed to fetch'));
        await transferCaptain(link, 'p-002');
        expect(message()).toMatch(/not responding/);
    });
});

describe('prewarmCloudServices', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
        vi.unstubAllEnvs();
        vi.resetModules();
    });

    it('calls the health endpoint declared in the OpenAPI contract', async () => {
        vi.stubEnv('VITE_ROSTER_SERVICE_URL', 'https://roster.example');
        vi.stubEnv('VITE_ANALYTICS_SERVICE_URL', 'https://analytics.example');
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response()));
        vi.resetModules();
        const { prewarmCloudServices } = await import('./main.js');

        prewarmCloudServices();

        expect(fetch.mock.calls.map(([url]) => url)).toEqual([
            'https://roster.example/api/v1/health',
            'https://analytics.example/api/v1/health'
        ]);
    });
});
