import { AppSetup, CentralSetup } from './hub' ;

// Each tells why something can't be used now, or null if it can

export function whyGatewayInactive( setup:CentralSetup, name:string ):string | null {
  const gateway = setup.gateways[ name ] ;
  if( !gateway ) return 'This gateway doesn\'t exist any more' ;
  return gateway.enabled ? null : 'This gateway is switched off' ;
}

/** Of a model, or of the model that an alias stands for. */
export function whyInactive( setup:CentralSetup, name:string ):string | null {
  const id = setup.aliases[ name ] ?? name ;
  const model = setup.models[ id ] ;
  const subject = id === name ? 'This model' : `Its model ${id}` ;
  if( !model ) return `${subject} doesn't exist any more` ;
  if( !model.enabled ) return `${subject} is switched off` ;
  return whyGatewayInactive( setup, model.gateway ) === null ? null
                                                             : `The gateway ${model.gateway} is switched off` ;
}

/** Where a root or a fallback names it. The application can switch off a model for itself. */
export function whyInactiveFor( app:AppSetup, setup:CentralSetup, name:string ):string | null {
  const why = whyInactive( setup, name ) ;
  if( why !== null ) return why ;
  const resolve = ( n:string ) => setup.aliases[ n ] ?? n ;
  const use = Object.entries( app.models ).find( ( [ n ] ) => resolve( n ) === resolve( name ) )?.[ 1 ] ;
  return use && !use.enabled ? 'This application has switched it off' : null ;
}
