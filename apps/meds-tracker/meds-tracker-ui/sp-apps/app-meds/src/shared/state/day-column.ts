import { Column, dateColumn } from '@aster/client-core' ;
import { Day } from '../entities/meds' ;

/** For days without a time, which would otherwise count as midnight in UTC. */
export function dayColumn<T>( value:( row:T ) => Day | null ):Column<T> {
  return dateColumn( row => {
    const day = value( row ) ;
    return day === null ? null : `${day}T00:00:00` ;
  } ) ;
}
