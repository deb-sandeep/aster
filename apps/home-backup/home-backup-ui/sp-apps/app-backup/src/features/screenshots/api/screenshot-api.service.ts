import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export interface MonthInfo {
  // Like 2026-01
  month:string ;
  count:number ;
  bytes:number ;
}

export interface ScreenshotSummary {
  configured:boolean ;
  count:number ;
  bytes:number ;
  // Without a time zone: as on the machine that made it
  newest:string | null ;
  // Fetched, but not filed
  waiting:number ;
  // Newest first
  months:MonthInfo[] ;
}

export interface ScreenshotMonth extends MonthInfo {
  // Times like 142500, by date like 2026-01-31. Both are in order
  days:Record<string, string[]> ;
}

export interface Screenshot {
  date:string ;
  time:string ;
}

@Injectable( {
  providedIn: 'root'
} )
export class ScreenshotApiService extends RemoteService {

  getSummary():Promise<ScreenshotSummary> {
    return this.getPromise( '/Screenshot' ) ;
  }

  getMonth( month:string ):Promise<ScreenshotMonth> {
    return this.getPromise( `/Screenshot/Month/${month}` ) ;
  }

  imageUrl( shot:Screenshot ):string {
    return `${this.apiRoot}/Screenshot/Image/${shot.date}/${shot.time}` ;
  }
}
