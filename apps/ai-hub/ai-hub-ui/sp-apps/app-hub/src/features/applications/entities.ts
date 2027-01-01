import { Field, FormValue } from '../../shared/components/form-dialog.component' ;
import { Bounds, Tier } from '../../shared/entities/hub' ;

const ALL_TIERS:Tier[] = [ 'LOCAL', 'FREE', 'PAID' ] ;

export const NEW_BOUNDS:Bounds = {
  tiers: [ 'LOCAL', 'FREE' ],
  models: null,
  dailyBudget: 0,
  monthlyBudget: 0,
  mayPin: false,
  httpsOnly: false,
  maxWaiting: 100,
} ;

export const BOUNDS_FIELDS:Field[] = [
  {
    name: 'LOCAL',
    label: 'Local models',
    type: 'check',
    heading: 'What it may use',
  },
  {
    name: 'FREE',
    label: 'Free cloud models',
    type: 'check',
    hint: 'Requests leave the house, and the provider may keep them',
  },
  {
    name: 'PAID',
    label: 'Paid cloud models',
    type: 'check',
    hint: 'They also need a budget',
  },
  {
    name: 'dailyBudget',
    label: 'Dollars a day',
    type: 'number',
    required: true,
    heading: 'Budget for paid models',
  },
  {
    name: 'monthlyBudget',
    label: 'Dollars a month',
    type: 'number',
    required: true,
    hint: 'When either is spent, its jobs go to other models, or wait',
  },
  {
    name: 'httpsOnly',
    label: 'Refuse its key on the address without encryption',
    type: 'check',
    heading: 'Access',
  },
  {
    name: 'mayPin',
    label: 'It may name a model itself, instead of a root',
    type: 'check',
  },
  {
    name: 'maxWaiting',
    label: 'Jobs that may wait at the same time',
    type: 'number',
    required: true,
  },
] ;

export function boundsToForm( bounds:Bounds ):FormValue {
  const tiers = Object.fromEntries( ALL_TIERS.map( t => [ t, bounds.tiers.includes( t ) ] ) ) ;
  return { ...bounds, ...tiers } ;
}

export function formToBounds( value:FormValue, models:string[] | null ):Bounds {
  return {
    tiers: ALL_TIERS.filter( t => value[ t ] ),
    models,
    dailyBudget: Number( value[ 'dailyBudget' ] ),
    monthlyBudget: Number( value[ 'monthlyBudget' ] ),
    mayPin: !!value[ 'mayPin' ],
    httpsOnly: !!value[ 'httpsOnly' ],
    maxWaiting: Number( value[ 'maxWaiting' ] ),
  } ;
}

/** Tells the page of an application, when it is opened, that it needs its first key. */
export const NEW_APPLICATION = 'new-application' ;
