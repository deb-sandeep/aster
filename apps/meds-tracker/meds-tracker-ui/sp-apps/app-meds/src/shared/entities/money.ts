/** Such as '₹1,24,500' or '₹82.50'. */
export function moneyText( rupees:number ):string {
  // Without the tiny errors of calculating with fractions
  const amount = Math.round( rupees * 100 ) / 100 ;
  return new Intl.NumberFormat( 'en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: Number.isInteger( amount ) ? 0 : 2,
  } ).format( amount ) ;
}

/** For a filter: also without the commas. */
export function moneyFilterText( rupees:number | null ):string {
  return rupees === null ? 'No price' : `${moneyText( rupees )} ${rupees}` ;
}

/** What the pharmacy usually gives, in percent. The server has the same, in Plan.java. */
export const USUAL_DISCOUNT = 10 ;

export function discounted( rupees:number, percent:number ):number {
  return rupees * ( 100 - percent ) / 100 ;
}

/** Null if the price isn't known. */
export function costOf( packPrice:number | null, packs:number ):number | null {
  return packPrice === null ? null : packPrice * packs ;
}

/** Of those that are known. */
export function totalOf( costs:( number | null )[] ):number {
  return costs.reduce<number>( ( sum, cost ) => sum + ( cost ?? 0 ), 0 ) ;
}
