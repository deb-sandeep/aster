import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { DayDetail, Journey, StudyApiService, TopicDetail } from '../api/study-api.service' ;

const HOUR = 3600 ;

/** The story behind the screenshots. Shared by the pages of the feature. */
@Injectable()
export class StudyStore {

  private api = inject( StudyApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  // What was asked for last. An answer that comes too late is ignored
  private wanted = '' ;

  readonly journey = signal<Journey | null>( null ) ;
  readonly day = signal<DayDetail | null>( null ) ;
  readonly topic = signal<TopicDetail | null>( null ) ;

  readonly totalHours = computed( () => this.hoursUntil().at( -1 )?.hours ?? 0 ) ;
  readonly studyDays = computed(
    () => this.journey()?.days.filter( day => day.seconds > 0 ) ?? [] ) ;

  /** Hours from the beginning to the end of each day. */
  readonly hoursUntil = computed( () => {
    let seconds = 0 ;
    return ( this.journey()?.days ?? [] ).map( day => {
      seconds += day.seconds ;
      return {
        date: day.date,
        hours: seconds / HOUR,
      } ;
    } ) ;
  } ) ;

  /** Like 2026-01, in order. Only those with images. */
  readonly months = computed( () => [ ...new Set(
    ( this.journey()?.days ?? [] ).filter( day => day.image ).map( day => day.date.slice( 0, 7 ) )
  ) ] ) ;

  async loadJourney( refresh = false ):Promise<void> {
    if( this.journey() && !refresh ) return ;
    try {
      this.journey.set( await this.api.getJourney() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async loadDay( date:string ):Promise<void> {
    this.wanted = date ;
    await this.load( date, () => this.api.getDay( date ), this.day ) ;
  }

  async loadTopic( id:number ):Promise<void> {
    this.wanted = `topic ${id}` ;
    await this.load( this.wanted, () => this.api.getTopic( id ), this.topic ) ;
  }

  private async load<T>( key:string, get:() => Promise<T>,
                         target:{ set( value:T | null ):void } ):Promise<void> {
    target.set( null ) ;
    try {
      const loaded = await get() ;
      if( this.wanted === key ) {
        target.set( loaded ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }
}
