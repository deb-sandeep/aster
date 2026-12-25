import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export interface StudyDay {
  // Like 2026-01-31
  date:string ;
  seconds:number ;
  sessions:number ;
  // Seconds by subject
  subjects:Record<string, number> ;
  // Time of the last image, like 235500
  image:string | null ;
}

export interface StudyTopic {
  id:number ;
  name:string ;
  subject:string | null ;
  seconds:number ;
  sessions:number ;
  days:number ;
  first:string ;
  last:string ;
}

export type MilestoneKind =
  'CURRENT_STREAK' | 'LONGEST_STREAK' | 'HARDEST_DAY' | 'HARDEST_WEEK' | 'TOTAL_HOURS' ;

export interface Milestone {
  kind:MilestoneKind ;
  from:string ;
  to:string ;
  // Days of a streak, otherwise hours
  value:number ;
}

export interface Journey {
  // Every day with an image or a session, in order
  days:StudyDay[] ;
  // The ones with the most time first
  topics:StudyTopic[] ;
  milestones:Milestone[] ;
}

export interface StudySession {
  id:number ;
  // Without a time zone: on the wall clock, like the images
  startedAt:string ;
  endedAt:string ;
  seconds:number ;
  type:string ;
  topicId:number | null ;
  topic:string | null ;
  subject:string | null ;
  // Like "2026-01-31 142500"
  images:string[] ;
}

export interface DayDetail {
  date:string ;
  // Of all images, like 142500
  times:string[] ;
  sessions:StudySession[] ;
  previous:string | null ;
  next:string | null ;
}

export interface TopicDetail {
  topic:StudyTopic ;
  sessions:StudySession[] ;
}

@Injectable( {
  providedIn: 'root'
} )
export class StudyApiService extends RemoteService {

  getJourney():Promise<Journey> {
    return this.getPromise( '/Study' ) ;
  }

  getDay( date:string ):Promise<DayDetail> {
    return this.getPromise( `/Study/Day/${date}` ) ;
  }

  getTopic( id:number ):Promise<TopicDetail> {
    return this.getPromise( `/Study/Topic/${id}` ) ;
  }
}
