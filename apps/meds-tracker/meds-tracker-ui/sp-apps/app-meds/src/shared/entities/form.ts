import { Form, PackType } from './meds' ;

export interface FormInfo {
  id:Form ;
  label:string ;
  unit:string ;
  units:string ;
  // Every dose is a multiple of it
  step:number ;
  usualPack:PackType ;
  usualSize:number ;
}

// The server has the same list, in Form.java
export const FORMS:FormInfo[] = [
  { id: 'TABLET', label: 'Tablet', unit: 'tablet', units: 'tablets', step: 0.25, usualPack: 'STRIP', usualSize: 15 },
  { id: 'CAPSULE', label: 'Capsule', unit: 'capsule', units: 'capsules', step: 1, usualPack: 'STRIP', usualSize: 10 },
  { id: 'SYRUP', label: 'Syrup', unit: 'ml', units: 'ml', step: 0.5, usualPack: 'BOTTLE', usualSize: 200 },
  { id: 'SPRAY', label: 'Spray', unit: 'puff', units: 'puffs', step: 1, usualPack: 'UNIT', usualSize: 120 },
] ;

/** For an open bottle, whose content can only be estimated. */
export const BOTTLE_PARTS = [
  { label: '¼', part: 0.25 },
  { label: '½', part: 0.5 },
  { label: '¾', part: 0.75 },
] ;

export const PACK_TYPES:PackType[] = [ 'STRIP', 'BOTTLE', 'UNIT' ] ;

export function infoOf( form:Form ):FormInfo {
  return FORMS.find( f => f.id === form )! ;
}

export function packName( type:PackType, count:number ):string {
  return type.toLowerCase() + ( count === 1 ? '' : 's' ) ;
}

/** Such as '12 tablets'. */
export function amountText( amount:number, form:Form ):string {
  const info = infoOf( form ) ;
  return `${amount} ${amount === 1 ? info.unit : info.units}` ;
}

/** Such as 'bottles of 200 ml'. */
export function packText( count:number, item:{ packType:PackType ; packSize:number ; form:Form } ):string {
  return `${packName( item.packType, count )} of ${amountText( item.packSize, item.form )}` ;
}

/** Such as '2 strips, 4 loose' or '1 bottle, 80 ml loose'. */
export function stockText( amount:number,
                           m:{ packType:PackType ; packSize:number ; form:Form } ):string {
  const full = Math.floor( amount / m.packSize ) ;
  // Without the tiny errors of calculating with fractions
  const loose = Math.round( ( amount - full * m.packSize ) * 100 ) / 100 ;
  const isCounted = m.form === 'TABLET' || m.form === 'CAPSULE' ;
  const looseText = ( isCounted ? loose : amountText( loose, m.form ) ) + ' loose' ;
  const fullText = `${full} ${packName( m.packType, full )}` ;
  if( loose === 0 ) return fullText ;
  return full === 0 ? looseText : `${fullText}, ${looseText}` ;
}
