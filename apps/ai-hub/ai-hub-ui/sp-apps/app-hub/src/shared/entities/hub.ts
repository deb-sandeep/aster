export type Tier = 'LOCAL' | 'FREE' | 'PAID' ;

// ---------------- Configuration ----------------

export interface Gateway {
  type:'OLLAMA' | 'OPENROUTER' | 'WHISPER' ;
  url:string ;
  enabled:boolean ;
  cloud:boolean ;
  connectTimeoutSeconds:number ;
  cooldownSeconds:number ;
  maxParallel:number ;
  rpm:number ;
  rpd:number ;
}

export interface Price {
  input:number | null ;
  output:number | null ;
}

export interface Model {
  gateway:string ;
  modelId:string | null ;
  displayName:string | null ;
  enabled:boolean ;
  cloud:boolean ;
  maxParallel:number ;
  rpm:number ;
  rpd:number ;
  contextTokens:number | null ;
  price:Price | null ;
  images:boolean ;
  schema:boolean ;
}

export interface CentralSetup {
  gateways:Record<string, Gateway> ;
  models:Record<string, Model> ;
  aliases:Record<string, string> ;
}

export interface Central {
  // Null before the first change
  version:number | null ;
  setup:CentralSetup ;
  gatewaysWithKey:string[] ;
  tiers:Record<string, Tier> ;
}

export interface GatewayTest {
  problem:string | null ;
  models:string[] ;
}

export interface Root {
  models:string[] ;
  localOnly:boolean ;
  cacheHours:number ;
}

export interface Sampler {
  temperature:number | null ;
  topK:number | null ;
  topP:number | null ;
  presencePenalty:number | null ;
  frequencyPenalty:number | null ;
  repeatPenalty:number | null ;
}

export interface ModelUse {
  enabled:boolean ;
  maxParallel:number ;
  timeoutSeconds:number ;
  retries:number ;
  reasoning:boolean ;
  reasoningEffort:string | null ;
  maxOutputTokens:number | null ;
  sampler:Sampler | null ;
  schema:boolean ;
  promptCaching:boolean ;
  rpm:number ;
  rpd:number ;
  fallback:Record<string, string[]> ;
}

export interface AppSetup {
  roots:Record<string, Root> ;
  models:Record<string, ModelUse> ;
}

export interface Bounds {
  tiers:Tier[] ;
  // Null for all of its tiers
  models:string[] | null ;
  dailyBudget:number ;
  monthlyBudget:number ;
  mayPin:boolean ;
  httpsOnly:boolean ;
  maxWaiting:number ;
}

export interface Budget {
  spentToday:number ;
  dailyBudget:number ;
  spentThisMonth:number ;
  monthlyBudget:number ;
}

export interface Application {
  id:number ;
  name:string ;
  enabled:boolean ;
  bounds:Bounds ;
  version:number | null ;
  setup:AppSetup ;
  problems:string[] ;
  budget:Budget ;
}

export interface AppKey {
  id:number ;
  createdAt:string ;
  lastUsedAt:string | null ;
  revokedAt:string | null ;
}

export interface Version {
  id:number ;
  content:string | null ;
  createdBy:string ;
  createdAt:string ;
  note:string | null ;
}

export interface Saved {
  version:number ;
  brokenApps:string[] ;
}

export interface HubEvent {
  id:number ;
  at:string ;
  loginName:string ;
  action:string ;
  target:string | null ;
  detail:string | null ;
}

export interface Setting {
  groupName:string ;
  configName:string ;
  value:string ;
  description:string ;
}

// ---------------- Live ----------------

export interface Hold {
  kind:string ;
  reason:string ;
  until:string | null ;
}

export interface LiveGateway {
  name:string ;
  enabled:boolean ;
  running:number ;
  max:number ;
  hold:Hold | null ;
}

export interface LiveModel {
  name:string ;
  displayName:string ;
  gateway:string ;
  tier:Tier ;
  enabled:boolean ;
  running:number ;
  max:number ;
  waiting:number ;
  today:number ;
  perDay:number ;
  averageMs:number | null ;
  passthrough:boolean ;
  hold:Hold | null ;
}

export interface RunningJob {
  job:number ;
  app:string ;
  root:string ;
  purpose:string | null ;
  model:string ;
  tier:Tier ;
  attempt:number ;
  since:string ;
}

export interface WaitingJob {
  job:number ;
  app:string ;
  root:string ;
  purpose:string | null ;
  due:string ;
  // The one it would go to next
  model:string | null ;
  // Why that one can't take it now
  held:string | null ;
  attempts:number ;
  since:string ;
}

export interface EndedJob {
  job:number ;
  at:string ;
  app:string ;
  root:string ;
  purpose:string | null ;
  state:string ;
  model:string | null ;
  tier:Tier | null ;
  fromCache:boolean ;
  elapsedMs:number ;
  tokens:number | null ;
  cost:number | null ;
  steps:{ model:string ; outcome:string }[] ;
}

export interface Minute {
  minute:string ;
  onLocal:number ;
  free:number ;
  paid:number ;
  failed:number ;
}

export interface LiveView {
  at:string ;
  // Why nothing is sent. Null if all is well
  stopped:string | null ;
  waitingTotal:number ;
  runningTotal:number ;
  paidToday:number ;
  gateways:LiveGateway[] ;
  models:LiveModel[] ;
  running:RunningJob[] ;
  waiting:WaitingJob[] ;
  ended:EndedJob[] ;
  minutes:Minute[] ;
}

// ---------------- Audit ----------------

export interface Job {
  id:number ;
  appId:number ;
  appName:string ;
  callerId:string | null ;
  root:string ;
  purpose:string | null ;
  ref:string | null ;
  due:string ;
  state:string ;
  followsId:number | null ;
  fromCache:boolean ;
  createdAt:string ;
  startedAt:string | null ;
  endedAt:string | null ;
  attempts:number ;
  model:string | null ;
  tier:Tier | null ;
  failureKind:string | null ;
  failure:string | null ;
  requestBytes:number ;
  replyBytes:number ;
  prunedAt:string | null ;
}

export interface Attempt {
  number:number ;
  model:string ;
  modelId:string ;
  gateway:string ;
  tier:Tier ;
  reason:string ;
  outcome:string ;
  failureKind:string | null ;
  failure:string | null ;
  startedAt:string ;
  elapsedMs:number | null ;
  tokensIn:number | null ;
  tokensCached:number | null ;
  tokensOut:number | null ;
  tokensReasoning:number | null ;
  cost:number | null ;
  costSource:string | null ;
  // How much speech was written down. Null for other requests
  audioMs:number | null ;
}

export interface JobDetail {
  job:Job ;
  attempts:Attempt[] ;
}

/** What is undefined isn't searched for. */
/** Several values of app, state and tier are separated by commas. */
/** One page of a list. */
export interface Found<T> {
  rows:T[] ;
  total:number ;
  // The newest of all pages
  lastId:number ;
}

export interface AppName {
  id:number ;
  name:string ;
}

export interface EventChoices {
  people:string[] ;
  actions:string[] ;
}

export interface EventFilter {
  ids?:string ;
  search?:string ;
  from?:string ;
  to?:string ;
  by?:string ;
  action?:string ;
  target?:string ;
  detail?:string ;
  maxId?:number ;
}

export interface JobFilter {
  ids?:string ;
  search?:string ;
  app?:string ;
  root?:string ;
  purpose?:string ;
  ref?:string ;
  model?:string ;
  state?:string ;
  tier?:string ;
  from?:string ;
  to?:string ;
  minId?:number ;
  maxId?:number ;
  minAttempts?:number ;
  maxAttempts?:number ;
  minTook?:number ;
  maxTook?:number ;
}

/** The answer, as the application gets it. */
export interface JobAnswer {
  id:number ;
  state:string ;
  text?:string ;
  json?:unknown ;
  model?:string ;
  tier?:string ;
  attempts?:number ;
  fromCache?:boolean ;
  cost?:number ;
  elapsedMs?:number ;
  failure?:{ kind:string ; reason:string } ;
}

// ---------------- Storage ----------------

export interface Size {
  name:string ;
  bytes:number ;
  count:number ;
}

export interface PruneRequest {
  from:string ;
  // The last day
  to:string ;
  app:string | null ;
  rows:boolean ;
}

export interface Pruning {
  active:boolean ;
  what:string ;
  total:number ;
  done:number ;
  freedBytes:number ;
  problem:string | null ;
}

export interface StorageOverview {
  forecast:{
    usedBytes:number ;
    freeBytes:number ;
    stopAtBytes:number ;
    growthPerDay:number | null ;
    daysLeft:number | null ;
  } ;
  byKind:Size[] ;
  byApp:Size[] ;
  byMonth:Size[] ;
  pruning:Pruning | null ;
  stopped:string | null ;
}

// ---------------- Usage ----------------

export interface UsageLine {
  day:string ;
  app:string ;
  root:string ;
  purpose:string ;
  model:string ;
  tier:Tier ;
  requests:number ;
  failures:number ;
  tokensIn:number ;
  tokensOut:number ;
  cost:number ;
  audioMs:number ;
}

export interface UsageReport {
  lines:UsageLine[] ;
  whyPaid:{ app:string ; model:string ; reason:string ; requests:number ; cost:number }[] ;
  cached:{ jobs:number ; tokensIn:number ; tokensOut:number } ;
  saved:{ comparedWith:string | null ; amount:number | null } ;
}
