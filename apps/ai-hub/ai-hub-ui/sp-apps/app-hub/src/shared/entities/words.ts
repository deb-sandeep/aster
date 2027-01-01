import { Tier } from './hub' ;

const UNITS = [ 'B', 'KB', 'MB', 'GB', 'TB' ] ;

export const TIER_NAMES:Record<Tier, string> = {
  LOCAL: 'Local',
  FREE: 'Free',
  PAID: 'Paid',
} ;

const KINDS:Record<string, string> = {
  RATE_LIMITED_RPM: 'rate limit',
  RATE_LIMITED_RPD: 'daily limit',
  UNREACHABLE: 'not reachable',
  SERVER_ERROR: 'server error',
  TIMEOUT: 'timeout',
  BAD_REPLY: 'bad reply',
  TRUNCATED: 'cut off',
  BUDGET: 'budget spent',
  PASSTHROUGH: 'passed through',
  OTHER: 'error',
  interrupted: 'interrupted',
} ;

export function kindText( kind:string ):string {
  return KINDS[ kind ] ?? kind ;
}

export function bytesText( bytes:number ):string {
  const power = bytes < 1 ? 0 : Math.min( Math.floor( Math.log10( bytes ) / 3 ), UNITS.length - 1 ) ;
  const value = bytes / 1000 ** power ;
  return `${value.toFixed( power === 0 || value >= 100 ? 0 : 1 )} ${UNITS[ power ]}` ;
}

/** Small amounts with more digits, since a single request costs fractions of a cent. */
export function dollars( amount:number | null ):string {
  if( amount === null ) return '–' ;
  if( amount === 0 ) return '$0' ;
  return `$${amount.toFixed( Math.abs( amount ) < 0.1 ? 4 : 2 )}` ;
}

export function seconds( ms:number | null ):string {
  if( ms === null ) return '–' ;
  if( ms < 60_000 ) return `${( ms / 1000 ).toFixed( ms < 10_000 ? 1 : 0 )} s` ;
  const minutes = Math.round( ms / 60_000 ) ;
  return minutes < 120 ? `${minutes} min` : `${Math.round( minutes / 60 )} h` ;
}

export function count( n:number ):string {
  return n.toLocaleString( 'en' ) ;
}

function pad( n:number ):string {
  return String( n ).padStart( 2, '0' ) ;
}

export function timeText( at:string ):string {
  const d = new Date( at ) ;
  return `${pad( d.getHours() )}:${pad( d.getMinutes() )}:${pad( d.getSeconds() )}` ;
}

/** yyyy-MM-dd in the browser's time zone. */
export function dayText( d:Date ):string {
  return `${d.getFullYear()}-${pad( d.getMonth() + 1 )}-${pad( d.getDate() )}` ;
}

export function daysAgo( days:number ):string {
  const d = new Date() ;
  d.setDate( d.getDate() - days ) ;
  return dayText( d ) ;
}

/** The time, with its day unless that is today. */
export function whenText( at:string | null ):string {
  if( at === null ) return '–' ;
  const day = dayText( new Date( at ) ) ;
  return ( day === daysAgo( 0 ) ? '' : `${day} ` ) + timeText( at ).slice( 0, 5 ) ;
}

// SETUP_CHANGED becomes 'setup changed'
export function actionText( action:string ):string {
  return action.toLowerCase().replaceAll( '_', ' ' ) ;
}

export function textOf( event:Event ):string {
  return ( event.target as HTMLInputElement ).value ;
}

export function isChecked( event:Event ):boolean {
  return ( event.target as HTMLInputElement ).checked ;
}

export interface Named<T> {
  name:string ;
  value:T ;
}

/** The entries of a record, for a loop in a template. */
export function named<T>( record:Record<string, T> ):Named<T>[] {
  return Object.entries( record ).map( ( [ name, value ] ) => ( {
    name,
    value,
  } ) ) ;
}
