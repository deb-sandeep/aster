import { amountText, infoOf } from './form' ;
import { Form, Ingredient, StrengthUnit } from './meds' ;

const UNITS:Record<StrengthUnit, string> = {
  MCG: ' mcg',
  MG: ' mg',
  G: ' g',
  IU: ' IU',
  PERCENT: '%'
} ;

/** Such as '500 mg', '125 mg in 5 ml' or '50 mcg per puff'. Empty if it isn't known. */
export function strengthText( i:Ingredient, form:Form ):string {
  if( i.strength === null || i.strengthUnit === null ) return '' ;
  const strength = i.strength + UNITS[ i.strengthUnit ] ;
  if( i.perAmount === null ) return strength ;
  if( i.perAmount !== 1 ) return `${strength} in ${amountText( i.perAmount, form )}` ;
  // Nobody says 'per tablet'
  return form === 'TABLET' || form === 'CAPSULE' ? strength : `${strength} per ${infoOf( form ).unit}` ;
}
