/*
 * Takes the screenshots of the help. The pages are the real ones, and all
 * data is made up: nothing is asked of the hub's server.
 *
 * It needs 'ng serve app-hub' and the stand-in gateway, and Playwright, which
 * isn't part of this project. Run it from the root of the repository with
 * anything that calls it with a page, such as 'browser_run_code_unsafe' of
 * Playwright's MCP server.
 */
async page => {
  const ROOT = 'http://localhost:4206/apps/ai-hub/hub/' ;
  const FOLDER = 'apps/ai-hub/ai-hub-ui/sp-apps/app-hub/src/features/help/content/screenshots/' ;
  const NOW = new Date( '2027-03-18T14:31:20' ).getTime() ;
  const ago = seconds => new Date( NOW - seconds * 1000 ).toISOString() ;
  const DAY = 86_400 ;

  // ---------------- Configuration ----------------

  const QWEN = 'qwen4:35b', GEMMA = 'gemma4:12b', FREE = 'nvidia/nemotron-vl:free', SPEECH = 'whisper-large', PAID = 'deepseek/deepseek-flash' ;
  const gateway = values => ( { type: 'OLLAMA', url: 'http://localhost:11434', enabled: true, cloud: false, connectTimeoutSeconds: 5,
                                cooldownSeconds: 60, maxParallel: 3, rpm: 0, rpd: 0, ...values } ) ;
  const model = values => ( { modelId: null, enabled: true, cloud: false, maxParallel: 0, rpm: 0, rpd: 0, contextTokens: null, price: null,
                              images: true, schema: true, ...values } ) ;
  const central = {
    version: 12,
    setup: {
      gateways: {
        Studio: gateway( {} ),
        OpenRouter: gateway( { type: 'OPENROUTER', url: 'https://openrouter.ai/api/v1', cloud: true, maxParallel: 4, cooldownSeconds: 300 } ),
        Whisper: gateway( { type: 'WHISPER', url: 'http://localhost:8178', maxParallel: 1 } ),
      },
      models: {
        [ QWEN ]: model( { gateway: 'Studio', displayName: 'Qwen large', maxParallel: 2, contextTokens: 32768 } ),
        [ GEMMA ]: model( { gateway: 'Studio', displayName: 'Gemma small', contextTokens: 16384 } ),
        [ FREE ]: model( { gateway: 'OpenRouter', displayName: 'Nemotron free', rpm: 20, rpd: 1000, price: { input: 0, output: 0 } } ),
        [ PAID ]: model( { gateway: 'OpenRouter', displayName: 'DeepSeek', price: { input: 0.3, output: 1.2 }, images: false } ),
        [ SPEECH ]: model( { gateway: 'Whisper', displayName: 'Whisper', images: false, schema: false } ),
        'mistral-nano:latest': model( { gateway: 'Studio', displayName: 'Mistral nano', enabled: false } ),
      },
      aliases: { 'local-large': QWEN, 'free-vision': FREE, 'local-tiny': 'mistral-nano:latest' },
    },
    gatewaysWithKey: [ 'OpenRouter' ],
    tiers: { [ QWEN ]: 'LOCAL', [ GEMMA ]: 'LOCAL', [ FREE ]: 'FREE', [ PAID ]: 'PAID', [ SPEECH ]: 'LOCAL', 'mistral-nano:latest': 'LOCAL' },
  } ;
  const use = values => ( { enabled: true, maxParallel: 2, timeoutSeconds: 180, retries: 1, reasoning: false, reasoningEffort: null,
                            maxOutputTokens: null, sampler: null, schema: true, promptCaching: false, rpm: 0, rpd: 0, fallback: {}, ...values } ) ;
  const app = ( id, name, tiers, day, month, spent, roots, models ) => ( {
    id, name, enabled: true, version: 20 + id, problems: [],
    bounds: { tiers, models: null, dailyBudget: day, monthlyBudget: month, mayPin: false, httpsOnly: name === 'Finance', maxWaiting: 100 },
    setup: { roots, models },
    budget: { spentToday: spent[ 0 ], dailyBudget: day, spentThisMonth: spent[ 1 ], monthlyBudget: month },
  } ) ;
  let isKeyMade = false ;
  const root = ( models, localOnly = false, cacheHours = 0 ) => ( { models, localOnly, cacheHours } ) ;
  const apps = [
    app( 1, 'Finance', [ 'LOCAL' ], 0, 0, [ 0, 0 ], { news: root( [ QWEN ], true ) }, { [ QWEN ]: use( {} ) } ),
    app( 2, 'Flashcards', [ 'LOCAL', 'FREE', 'PAID' ], 0.5, 5, [ 0.0412, 1.37 ],
         { default: root( [ QWEN ] ), explain: root( [ QWEN, GEMMA ], false, 168 ), quiz: root( [ QWEN ] ), dictation: root( [ SPEECH ] ) },
         { [ QWEN ]: use( { fallback: { default: [ FREE ], badReply: [ PAID ] } } ),
           [ GEMMA ]: use( { timeoutSeconds: 60, fallback: { default: [ QWEN, 'local-tiny' ] } } ),
           'local-tiny': use( {} ),
           [ FREE ]: use( { fallback: { default: [ PAID ] } } ),
           [ PAID ]: use( { retries: 0, maxOutputTokens: 2000 } ),
           [ SPEECH ]: use( {} ) } ),
    app( 3, 'Palette', [ 'LOCAL', 'FREE' ], 0, 0, [ 0, 0 ], { default: root( [ GEMMA ] ) },
         { [ GEMMA ]: use( { fallback: { default: [ FREE ] } } ), [ FREE ]: use( {} ) } ),
  ] ;
  const versions = [ [ 12, 0.2, 'Model ' + FREE ], [ 11, 3, 'Alias local-large' ], [ 10, 3.1, 'Model ' + GEMMA ], [ 9, 16, 'Gateway OpenRouter' ] ]
    .map( ( [ id, days, note ] ) => ( { id, content: null, createdBy: 'operator', createdAt: ago( days * DAY ), note } ) ) ;

  // ---------------- Live ----------------

  const liveModel = ( name, values ) => ( { name, displayName: central.setup.models[ name ].displayName, gateway: central.setup.models[ name ].gateway,
                                            tier: central.tiers[ name ], enabled: true, running: 0, max: 0, waiting: 0, today: 0, perDay: 0,
                                            averageMs: null, passthrough: false, hold: null, ...values } ) ;
  const running = ( job, name, purpose, m, seconds, attempt = 1 ) =>
    ( { job, app: name, root: 'default', purpose, model: m, tier: central.tiers[ m ], attempt, since: ago( seconds ) } ) ;
  const waiting = ( job, name, purpose, m, seconds, values = {} ) =>
    ( { job, app: name, root: 'default', purpose, due: 'NOW', model: m, held: null, attempts: 0, since: ago( seconds ), ...values } ) ;
  const ended = ( job, seconds, name, purpose, m, elapsedMs, tokens, values = {} ) =>
    ( { job, at: ago( seconds ), app: name, root: 'default', purpose, state: 'DONE', model: m, tier: central.tiers[ m ], fromCache: false, elapsedMs,
        tokens, cost: 0, steps: [ { model: m, outcome: 'OK' } ], ...values } ) ;
  const live = {
    at: new Date( NOW ).toISOString(), stopped: null, waitingTotal: 4, runningTotal: 4, paidToday: 0.0412,
    gateways: [ { name: 'Studio', enabled: true, running: 3, max: 3, hold: null }, { name: 'OpenRouter', enabled: true, running: 1, max: 4, hold: null } ],
    models: [
      liveModel( QWEN, { running: 2, max: 2, waiting: 3, today: 412, averageMs: 8300 } ),
      liveModel( GEMMA, { running: 1, today: 268, averageMs: 2400 } ),
      liveModel( FREE, { today: 37, perDay: 1000, averageMs: 5100, waiting: 1,
                         hold: { kind: 'RATE_LIMITED_RPM', reason: 'Its provider is busy', until: ago( -95 ) } } ),
      liveModel( PAID, { running: 1, today: 14, averageMs: 3200 } ),
    ],
    running: [ running( 1843, 'Flashcards', 'quiz', QWEN, 6 ), running( 1846, 'Finance', 'news-summary', QWEN, 4 ),
               running( 1849, 'Palette', 'name-colour', GEMMA, 1 ), running( 1841, 'Flashcards', 'quiz', PAID, 2, 3 ) ],
    waiting: [ waiting( 1847, 'Flashcards', 'quiz', QWEN, 5 ), waiting( 1848, 'Finance', 'news-summary', QWEN, 3 ),
               waiting( 1850, 'Palette', 'name-colour', FREE, 2, { held: 'RATE_LIMITED_RPM' } ),
               waiting( 1822, 'Flashcards', 'weekly-review', QWEN, 190, { due: 'TODAY' } ) ],
    ended: [
      ended( 1845, 3, 'Palette', 'name-colour', GEMMA, 2100, 431 ),
      ended( 1842, 9, 'Flashcards', 'quiz', PAID, 21400, 3120, { cost: 0.0024, steps: [ { model: QWEN, outcome: 'BAD_REPLY' },
                                                                                          { model: QWEN, outcome: 'BAD_REPLY' }, { model: PAID, outcome: 'OK' } ] } ),
      ended( 1844, 14, 'Flashcards', 'explain-term', QWEN, 40, 0, { fromCache: true, steps: [] } ),
      ended( 1840, 26, 'Finance', 'news-summary', QWEN, 9700, 5210 ),
      ended( 1838, 41, 'Flashcards', 'quiz', QWEN, 181200, 0, { state: 'FAILED', steps: [ { model: QWEN, outcome: 'TIMEOUT' } ] } ),
      ended( 1839, 55, 'Palette', 'name-colour', GEMMA, 2600, 447 ),
    ],
    minutes: Array.from( { length: 60 }, ( _, i ) => ( {
      minute: new Date( Math.floor( NOW / 60_000 ) * 60_000 - ( 59 - i ) * 60_000 ).toISOString(),
      onLocal: Math.round( 7 + 5 * Math.sin( i / 7 ) + ( i * 7 ) % 4 ), free: i % 5 === 0 ? 2 : i % 3 === 0 ? 1 : 0, paid: i % 11 === 4 ? 1 : 0,
      failed: i % 17 === 9 ? 1 : 0,
    } ) ),
  } ;

  // ---------------- Audit ----------------

  const job = ( id, seconds, name, rootName, purpose, ref, m, attempts, tookSeconds, values = {} ) => ( {
    id, appId: apps.find( a => a.name === name ).id, appName: name, callerId: null, root: rootName, purpose, ref, due: 'NOW', state: 'DONE',
    followsId: null, fromCache: false, createdAt: ago( seconds ), startedAt: ago( seconds ), endedAt: ago( seconds - tookSeconds ), attempts, model: m,
    tier: central.tiers[ m ], failureKind: null, failure: null, requestBytes: 2100, replyBytes: 7400, prunedAt: null, ...values } ) ;
  const jobs = [
    job( 1845, 5, 'Palette', 'default', 'name-colour', 'swatch-17', GEMMA, 1, 2.1 ),
    job( 1844, 14, 'Flashcards', 'explain', 'explain-term', 'card-512', QWEN, 0, 0, { fromCache: true } ),
    job( 1842, 30, 'Flashcards', 'quiz', 'quiz', 'chapter-7', PAID, 3, 21.4 ),
    job( 1840, 36, 'Finance', 'news', 'news-summary', null, QWEN, 1, 9.7 ),
    job( 1839, 58, 'Palette', 'default', 'name-colour', 'swatch-16', GEMMA, 1, 2.6 ),
    job( 1838, 222, 'Flashcards', 'quiz', 'quiz', 'chapter-6', QWEN, 1, 181.2, { state: 'FAILED', failureKind: 'timeout', failure: 'No complete reply in 180 seconds' } ),
    job( 1837, 240, 'Flashcards', 'explain', 'explain-term', 'card-498', GEMMA, 1, 3.4 ),
  ] ;
  const attempt = ( number, m, reason, seconds, elapsedMs, tokensIn, tokensOut, values = {} ) => ( {
    number, model: m, modelId: m, gateway: central.setup.models[ m ].gateway, tier: central.tiers[ m ], reason, outcome: 'OK', failureKind: null,
    failure: null, startedAt: ago( seconds ), elapsedMs, tokensIn, tokensCached: 0, tokensOut, tokensReasoning: 0, cost: 0, costSource: null, audioMs: null, ...values } ) ;
  const badReply = { outcome: 'FAILED', failureKind: 'BAD_REPLY', failure: 'The reply doesn\'t follow the schema: $.questions: must have at least 3 items' } ;
  const paidAttempts = [
    attempt( 1, QWEN, 'in its root', 30, 8900, 640, 410, badReply ),
    attempt( 2, QWEN, 'retry after bad reply', 21, 8600, 640, 395, badReply ),
    attempt( 3, PAID, `after ${QWEN} failed: bad reply`, 12, 3200, 655, 380, { cost: 0.0024, costSource: 'REPORTED' } ),
  ] ;
  const ask = { root: 'quiz', prompt: 'Write three questions about osmosis, with their answers.', schema: { type: 'object' }, purpose: 'quiz', ref: 'chapter-7' } ;
  const questions = { questions: [
    { question: 'What moves in osmosis?', answer: 'Water' },
    { question: 'What does it pass through?', answer: 'A membrane that holds back what is dissolved' },
    { question: 'Which way does it go?', answer: 'To the side where more is dissolved' },
  ] } ;
  const received = JSON.stringify( { status: 200, body: JSON.stringify( { message: { content: '{ "questions": [] }' } } ) } ) ;
  const content = {
    'request': JSON.stringify( ask ),
    'a1.sent': '{}', 'a1.received': received, 'a2.sent': '{}', 'a2.received': received, 'a3.sent': '{}', 'a3.received': received,
    'result': JSON.stringify( { id: 1842, state: 'DONE', text: JSON.stringify( questions ), json: questions, model: PAID, tier: 'paid', attempts: 3, cost: 0.0024 } ),
  } ;

  // ---------------- Usage and storage ----------------

  const usageOf = ( from, to ) => {
    const lines = [] ;
    const day = new Date( `${from}T12:00:00` ) ;
    for( let i = 0 ; day <= new Date( `${to}T23:00:00` ) ; i++, day.setDate( day.getDate() + 1 ) ) {
      const weekend = day.getDay() % 6 === 0 ? 0.5 : 1 ;
      const line = ( name, purpose, m, requests, failures, tokensIn, tokensOut, cost = 0, audioMs = 0 ) => lines.push( {
        day: day.toLocaleDateString( 'sv' ), app: name, root: 'default', purpose, model: m, tier: central.tiers[ m ], requests: Math.round( requests * weekend ),
        failures, tokensIn: Math.round( tokensIn * requests * weekend ), tokensOut: Math.round( tokensOut * requests * weekend ), cost: cost * weekend,
        audioMs: audioMs * weekend } ) ;
      line( 'Flashcards', 'explain-term', QWEN, 150 + ( i * 37 ) % 70, i % 3, 420, 210 ) ;
      line( 'Flashcards', 'quiz', QWEN, 60 + ( i * 23 ) % 40, 4 + i % 5, 640, 400 ) ;
      line( 'Flashcards', 'quiz', PAID, 8 + ( i * 5 ) % 9, 0, 650, 380, 0.02 + ( i % 7 ) * 0.008 ) ;
      line( 'Flashcards', 'question', SPEECH, 6 + ( i * 5 ) % 9, 0, 0, 0, 0, ( 6 + ( i * 5 ) % 9 ) * 14_000 ) ;
      line( 'Finance', 'news-summary', QWEN, 40 + ( i * 11 ) % 20, i % 2, 4200, 600 ) ;
      line( 'Palette', 'name-colour', GEMMA, 70 + ( i * 29 ) % 60, 0, 390, 40 ) ;
      line( 'Palette', 'name-colour', FREE, 12 + ( i * 7 ) % 15, i % 4 === 0 ? 2 : 0, 390, 40 ) ;
    }
    const paid = lines.filter( l => l.tier === 'PAID' ) ;
    const requests = paid.reduce( ( n, l ) => n + l.requests, 0 ) ;
    const cost = paid.reduce( ( n, l ) => n + l.cost, 0 ) ;
    const why = ( reason, part ) => ( { app: 'Flashcards', model: PAID, reason, requests: Math.round( requests * part ), cost: cost * part } ) ;
    return {
      lines,
      whyPaid: [ why( `after ${QWEN} failed: bad reply`, 0.75 ), why( `instead of ${FREE}, held back: daily limit`, 0.25 ) ],
      cached: { jobs: 1284, tokensIn: 540000, tokensOut: 268000 },
      saved: { comparedWith: PAID, amount: 9.84 },
    } ;
  } ;
  const GB = 1e9 ;
  const storage = {
    forecast: { usedBytes: 84.2 * GB, freeBytes: 412 * GB, stopAtBytes: 10 * GB, growthPerDay: 1.9 * GB, daysLeft: 211 },
    byKind: [ [ 'Images', 62.4, 18211 ], [ 'Replies', 13.6, 48930 ], [ 'Requests', 8.2, 48930 ] ],
    byApp: [ [ 'Flashcards', 12.9, 31877 ], [ 'Finance', 6.4, 5021 ], [ 'Palette', 2.5, 12032 ] ],
    byMonth: [ [ '2027-03', 9.1, 17790 ], [ '2027-02', 7.9, 18204 ], [ '2027-01', 4.8, 12936 ] ],
    pruning: null, stopped: null,
  } ;
  for( const k of [ 'byKind', 'byApp', 'byMonth' ] ) {
    storage[ k ] = storage[ k ].map( ( [ name, gb, count ] ) => ( { name, bytes: gb * GB, count } ) ) ;
  }

  // ---------------- Jobs and settings ----------------

  const run = ( id, days ) => ( { id, jobName: 'storage', trigger: 'SCHEDULE', triggeredBy: null, startedAt: new Date( new Date( NOW ).setHours( 3, 15, 0 ) - days * DAY * 1000 ).toISOString(),
                                  endedAt: new Date( new Date( NOW ).setHours( 3, 15, 2 ) - days * DAY * 1000 ).toISOString(), result: 'SUCCESS',
                                  remarks: 'Files and database agree', stackTrace: null, requestId: `a${id}` } ) ;
  const runs = [ 0, 1, 2, 3 ].map( d => run( 77 - d, d ) ) ;
  const settings = [
    [ 'stopAtFreeGb', '10', 'Sending stops when less than this is free, in GB' ],
    [ 'warnAtFreeGb', '50', 'Warn when less than this is free, in GB' ],
    [ 'warnAtDays', '30', 'Warn when space lasts for fewer days than this' ],
    [ 'errorAtDays', '7', 'Report an error when space lasts for fewer days than this' ],
    [ 'payHoursBeforeMidnight', '2', 'Hours before midnight UTC from which a job for \'today\' may use paid models' ],
    [ 'warnAtWaitingMinutes', '10', 'Warn when a job for \'now\' has waited for this many minutes' ],
    [ 'compareWith', PAID, 'Paid model whose price is used to estimate what was saved' ],
  ].map( ( [ configName, value, description ] ) => ( { groupName: 'Hub', configName, value, description } ) ) ;
  const events = [
    [ 0.5, 'operator', 'PASS_THROUGH_OFF', GEMMA, null ], [ 2, 'operator', 'PASS_THROUGH_ON', GEMMA, null ],
    [ 5, 'operator', 'SETUP_CHANGED', 'Gateways and models', 'Model ' + FREE ], [ 26, 'auditor', 'CONTENT_OPENED', 'Job 1611', 'Flashcards' ],
    [ 27, 'operator', 'KEY_CREATED', 'Palette', null ],
  ].map( ( [ hours, loginName, action, target, detail ], i ) => ( { id: 90 - i, at: ago( hours * 3600 ), loginName, action, target, detail } ) ) ;

  // ---------------- The stand-in for the server ----------------

  const answers = [
    [ 'GET /Setup/Central', () => central ],
    [ 'PUT /Setup/Central', null ],
    [ 'GET /ClientDataStore/Personal/models/hidesUnused', () => null ],
    [ 'GET /Setup/Central/Versions', () => versions ],
    [ 'POST /Setup/GatewayTest', () => ( { problem: null, models: [ GEMMA, 'mistral-nano:latest', QWEN ] } ) ],
    [ 'GET /Setup/App', () => apps ],
    [ 'GET /Setup/App/2', () => apps[ 1 ] ],
    [ 'GET /Setup/App/2/Key', () => [ ...( isKeyMade ? [ { id: 4, createdAt: ago( 0 ), lastUsedAt: null, revokedAt: null } ] : [] ),
                                      { id: 2, createdAt: ago( 41 * DAY ), lastUsedAt: ago( 40 ), revokedAt: null } ] ],
    [ 'POST /Setup/App/2/Key', () => { isKeyMade = true ; return 'aihub_EXAMPLE-ONLY-this-is-not-a-real-key' ; } ],
    [ 'GET /Setup/Event', () => ( { rows: events, total: 137, lastId: 90 } ) ],
    [ 'GET /Setup/Event/Choices', () => ( { people: [ 'auditor', 'operator' ], actions: [ 'KEY_CREATED', 'SETUP_CHANGED' ] } ) ],
    [ 'GET /NVPConfig/Hub', () => settings ],
    [ 'GET /Audit/Job', () => ( { rows: jobs, total: 1612, lastId: 1845 } ) ],
    [ 'GET /Audit/App', () => apps.map( ( { id, name } ) => ( { id, name } ) ) ],
    [ 'GET /Audit/Job/1842', () => ( { job: jobs[ 2 ], attempts: paidAttempts } ) ],
    [ 'GET /Audit/Content/1842', () => content ],
    [ 'GET /Audit/Storage', () => storage ],
    [ 'POST /Prune/Preview', () => ( { name: '', bytes: 4.8 * GB, count: 12936 } ) ],
    [ 'POST /Control/Dictation/2', () => ( { ticket: 'example', validSeconds: 60, maxSeconds: 120 } ) ],
    [ 'POST /Control/Try/2', () => 1842 ],
    [ 'GET /Control/Try/2/1842', () => ( { id: 1842, state: 'DONE', text: JSON.stringify( questions, null, 2 ), json: questions, model: PAID, tier: 'paid',
                                           attempts: 3, fromCache: false, cost: 0.0024, elapsedMs: 21400 } ) ],
    [ 'GET /Job', () => [ { name: 'storage', description: 'Notes how much space the audit takes, and compares files with the database', active: true,
                            schedule: '0 15 3 * * ?', nextRun: new Date( new Date( NOW ).setHours( 27, 15, 0 ) ).toISOString(), lastRun: runs[ 0 ] } ] ],
    [ 'GET /Job/Run', () => ( { runs, page: 0, totalPages: 1, totalRuns: runs.length } ) ],
  ] ;
  const reply = ( route, status, data, message ) => route.fulfill( {
    status, contentType: 'application/json',
    body: JSON.stringify( { data, executionResult: { status: status === 200 ? 'OK' : 'ERROR', message } } ) } ) ;
  const unknown = new Set() ;

  const context = await page.context().browser().newContext( { deviceScaleFactor: 2, viewport: { width: 1180, height: 800 } } ) ;
  const p = await context.newPage() ;
  const errors = [] ;
  p.on( 'pageerror', e => errors.push( e.message ) ) ;
  await p.clock.setFixedTime( NOW ) ;
  await p.route( '**/api/gateway/Alert/Count', route => reply( route, 200, 0 ) ) ;
  await p.route( '**/api/ai-hub/**', route => {
    const url = new URL( route.request().url() ) ;
    const path = url.pathname.replace( '/api/ai-hub', '' ) ;
    if( path === '/Usage/Report' ) return reply( route, 200, usageOf( url.searchParams.get( 'from' ), url.searchParams.get( 'to' ) ) ) ;
    const call = `${route.request().method()} ${path}` ;
    if( call === 'PUT /Setup/Central' ) {
      return reply( route, 409, [ `Palette: roots.default has no model that can be used. ${GEMMA}: it is turned off` ], 'This breaks applications' ) ;
    }
    const found = answers.find( a => a[ 0 ] === call ) ;
    if( !found ) unknown.add( call ) ;
    return found ? reply( route, 200, found[ 1 ]() ) : reply( route, 404, null, 'Not in the screenshots' ) ;
  } ) ;
  // No live reload: each picture that is saved would close the dialog of the next
  await p.routeWebSocket( /.*/, () => {} ) ;
  await p.routeWebSocket( /\/api\/ai-hub\/Live/, socket => socket.send( JSON.stringify( live ) ) ) ;
  await p.routeWebSocket( /\/Dictation\/Live/, socket => socket.onMessage( () => {
    socket.send( JSON.stringify( { state: 'ready' } ) ) ;
    socket.send( JSON.stringify( { state: 'hears', settled: 'Write three questions about osmosis, and explain why', newest: 'the answers are' } ) ) ;
  } ) ) ;
  // A microphone that hears a hum
  await p.addInitScript( () => {
    navigator.mediaDevices.getUserMedia = async () => {
      const c = new AudioContext(), hum = c.createOscillator(), quieter = c.createGain(), out = c.createMediaStreamDestination() ;
      quieter.gain.value = 0.12 ;
      hum.connect( quieter ).connect( out ) ;
      hum.start() ;
      return out.stream ;
    } ;
  } ) ;

  // ---------------- The pictures ----------------

  const taken = [] ;
  const open = async path => {
    await p.goto( ROOT + path ) ;
    await p.waitForSelector( '.page-content' ) ;
    await p.waitForTimeout( 500 ) ;
    // So that no button looks chosen
    await p.mouse.move( 700, 5 ) ;
  } ;
  // The whole page, as high as its content
  const whole = async ( name, max = 1000 ) => {
    await p.setViewportSize( { width: 1180, height: 400 } ) ;
    const needed = await p.evaluate( () => {
      const c = document.querySelector( '.page-content' ) ;
      return Math.ceil( c.getBoundingClientRect().top + window.scrollY + c.scrollHeight ) ;
    } ) ;
    await p.setViewportSize( { width: 1180, height: Math.min( max, Math.max( needed + 10, 640 ) ) } ) ;
    await p.waitForTimeout( 150 ) ;
    await p.screenshot( { path: `${FOLDER}${name}.png` } ) ;
    taken.push( `${name} ${needed}` ) ;
  } ;
  // From the top of one element to the bottom of another
  const part = async ( name, first, last = first ) => {
    await p.setViewportSize( { width: 1180, height: 2600 } ) ;
    await p.waitForTimeout( 150 ) ;
    const a = await first.boundingBox(), b = await last.boundingBox() ;
    const x = Math.min( a.x, b.x ) - 12, y = a.y - 10 ;
    await p.screenshot( { path: `${FOLDER}${name}.png`, clip: { x, y, width: Math.max( a.x + a.width, b.x + b.width ) + 12 - x, height: b.y + b.height + 10 - y } } ) ;
    taken.push( name ) ;
  } ;
  const heading = text => p.locator( 'h2', { hasText: new RegExp( `^\\s*${text}` ) } ).first() ;
  const button = ( text, within = p ) => within.locator( 'button', { hasText: new RegExp( `^\\s*${text}` ) } ).first() ;
  const dialog = async name => {
    // High enough for all of a long form
    await p.setViewportSize( { width: 1180, height: 2400 } ) ;
    await p.waitForTimeout( 400 ) ;
    await p.locator( '.dialog-container' ).first().screenshot( { path: `${FOLDER}${name}.png` } ) ;
    taken.push( name ) ;
  } ;

  // The row of a table that mentions something
  const row = text => p.locator( 'tr', { hasText: text } ).first() ;

  await open( 'live' ) ;
  await whole( 'live', 1200 ) ;
  await part( 'live-models', heading( 'Gateways and models' ), p.locator( '.page-content table' ).first() ) ;
  await part( 'live-jobs', p.locator( '.columns' ) ) ;

  await open( 'try' ) ;
  await p.locator( 'select' ).nth( 0 ).selectOption( { label: 'Flashcards' } ) ;
  await p.locator( 'select' ).nth( 1 ).selectOption( { label: 'quiz' } ) ;
  await p.locator( 'textarea' ).nth( 0 ).fill( ask.prompt ) ;
  await p.locator( 'textarea' ).nth( 1 ).fill( '{ "type": "object", "required": [ "questions" ] }' ) ;
  await button( 'Ask' ).click() ;
  await heading( 'How it got there' ).waitFor() ;
  await p.locator( 'reply-view' ).waitFor() ;
  await whole( 'try', 1200 ) ;
  await open( 'try' ) ;
  await p.locator( 'select' ).nth( 0 ).selectOption( { label: 'Flashcards' } ) ;
  await button( 'Dictate the prompt' ).click() ;
  await p.getByText( 'the answers are' ).waitFor() ;
  await p.waitForTimeout( 400 ) ;
  await part( 'try-dictation', p.locator( 'label', { has: p.locator( 'textarea' ) } ).first(), p.locator( '.dictation' ) ) ;
  await button( 'Cancel' ).click() ;

  await open( 'audit' ) ;
  await whole( 'audit' ) ;
  await p.getByLabel( 'Select job 1839' ).check() ;
  await p.getByLabel( 'Select job 1838' ).check() ;
  await part( 'audit-delete', p.locator( 'list-tools' ), p.locator( '.page-content .scroll' ) ) ;
  await button( 'User actions' ).click() ;
  await p.getByText( 'pass through off' ).waitFor() ;
  await whole( 'audit-actions' ) ;
  await button( 'Jobs', p.locator( '.page-content' ) ).click() ;
  await p.getByLabel( 'Filter State' ).first().waitFor() ;
  await p.setViewportSize( { width: 1180, height: 400 } ) ;
  await p.getByLabel( 'Filter State' ).first().click() ;
  await p.locator( '.panel:popover-open' ).getByLabel( 'failed' ).check() ;
  await p.locator( '.panel:popover-open' ).getByLabel( 'done' ).check() ;
  await p.waitForTimeout( 600 ) ;
  await p.screenshot( { path: `${FOLDER}table-filter.png` } ) ;
  taken.push( 'table-filter' ) ;
  await open( 'audit/1842' ) ;
  // Each text is formatted when it is in sight
  await p.setViewportSize( { width: 1180, height: 2400 } ) ;
  await p.locator( 'reply-view' ).nth( 1 ).waitFor() ;
  await whole( 'audit-job', 1440 ) ;

  await open( 'usage' ) ;
  await whole( 'usage', 1100 ) ;
  await part( 'usage-why', heading( 'Why did we pay' ), p.locator( 'h2:has-text("Why did we pay") + table' ) ) ;

  await open( 'models' ) ;
  await whole( 'models', 1200 ) ;
  await button( 'Edit', row( 'https://openrouter.ai' ) ).click() ;
  await dialog( 'models-gateway' ) ;
  await open( 'models' ) ;
  await button( 'Edit', row( FREE ) ).click() ;
  await dialog( 'models-model' ) ;
  await open( 'models' ) ;
  await button( 'Edit', row( GEMMA ) ).click() ;
  await p.locator( '.dialog-container' ).getByLabel( 'In use' ).uncheck() ;
  await p.locator( '.dialog-footer button' ).last().click() ;
  await p.getByText( 'This breaks applications' ).first().waitFor() ;
  await dialog( 'models-breaks' ) ;
  await open( 'models' ) ;
  await button( 'Versions' ).click() ;
  await dialog( 'models-versions' ) ;

  await open( 'applications' ) ;
  await whole( 'applications' ) ;
  await open( 'applications/2' ) ;
  await whole( 'application', 1400 ) ;
  await button( 'Edit', p.locator( '.page-content' ) ).click() ;
  await dialog( 'application-bounds' ) ;
  await open( 'applications/2' ) ;
  await button( 'Edit', row( 'explain' ) ).click() ;
  await dialog( 'application-root' ) ;
  await open( 'applications/2' ) ;
  await button( 'Edit', p.locator( '.heading:has-text("Models") + .scroll tr' ).filter( { hasText: QWEN } ).first() ).click() ;
  await dialog( 'application-model' ) ;
  // Too long for one picture: again, in two parts
  await p.setViewportSize( { width: 1180, height: 3600 } ) ;
  await p.waitForTimeout( 200 ) ;
  const form = await p.locator( '.dialog-container' ).boundingBox() ;
  const fallbacks = await p.locator( '.dialog-container' ).getByText( 'Where a job goes after a failure' ).boundingBox() ;
  const middle = fallbacks.y - 6, end = form.y + form.height ;
  await p.screenshot( { path: `${FOLDER}application-model.png`, clip: { ...form, height: middle - form.y } } ) ;
  await p.screenshot( { path: `${FOLDER}application-fallbacks.png`, clip: { ...form, y: middle, height: end - middle } } ) ;
  taken.push( 'application-fallbacks' ) ;
  await open( 'applications/2' ) ;
  await button( 'Replace' ).click() ;
  await button( 'Hide the key' ).waitFor() ;
  await part( 'application-key', heading( 'Keys' ), p.locator( '.new-key + table' ) ) ;

  await open( 'storage' ) ;
  await p.locator( 'input[type=date]' ).nth( 0 ).fill( '2027-01-01' ) ;
  await p.locator( 'input[type=date]' ).nth( 1 ).fill( '2027-01-31' ) ;
  await button( 'Show what it frees' ).click() ;
  await button( 'Prune' ).waitFor() ;
  await whole( 'storage' ) ;
  await part( 'storage-prune', heading( 'Prune' ), button( 'Prune' ) ) ;

  await open( 'jobs' ) ;
  await whole( 'jobs' ) ;
  await open( 'settings' ) ;
  await whole( 'settings' ) ;

  await context.close() ;
  return { taken, errors, unknown: [ ...unknown ] } ;
}
