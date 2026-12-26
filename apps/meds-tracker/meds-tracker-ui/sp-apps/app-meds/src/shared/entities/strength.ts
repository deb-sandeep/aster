import { amountText, infoOf } from './form' ;
import { Form, Strength, StrengthUnit } from './meds' ;

const UNITS:Record<StrengthUnit, string> = {
  MCG: ' mcg',
  MG: ' mg',
  G: ' g',
  IU: ' IU',
  PERCENT: '%'
} ;

/** Such as '500 mg', '125 mg in 5 ml' or '50 mcg per puff'. Empty if it isn't known. */
export function strengthText( s:Strength, form:Form ):string {
  if( s.strength === null || s.strengthUnit === null ) return '' ;
  const strength = s.strength + UNITS[ s.strengthUnit ] ;
  if( s.perAmount === null ) return strength ;
  if( s.perAmount !== 1 ) return `${strength} in ${amountText( s.perAmount, form )}` ;
  // Nobody says 'per tablet'
  return form === 'TABLET' || form === 'CAPSULE' ? strength : `${strength} per ${infoOf( form ).unit}` ;
}
