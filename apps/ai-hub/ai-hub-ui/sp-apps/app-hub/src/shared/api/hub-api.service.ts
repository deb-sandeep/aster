import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;
import { AppKey, Application, AppName, AppSetup, Bounds, Central, CentralSetup, EventChoices, EventFilter,
         Found, GatewayTest, HubEvent, Job, JobAnswer, JobDetail, JobFilter, PruneRequest, Pruning, Saved,
         Setting, Size, StorageOverview, UsageReport, Version } from '../entities/hub' ;
import { ListQuery } from '../state/paged-list' ;

/** What is empty is left out. */
function paramsOf( query:object ):URLSearchParams {
  const params = new URLSearchParams() ;
  for( const [ name, value ] of Object.entries( query ) ) {
    if( value !== undefined && value !== '' ) {
      params.set( name, String( value ) ) ;
    }
  }
  return params ;
}

@Injectable( {
  providedIn: 'root'
} )
export class HubApiService extends RemoteService {

  // ---------------- Configuration ----------------

  getCentral():Promise<Central> {
    return this.getPromise( '/Setup/Central' ) ;
  }

  /** @param force Also if it makes the routing of an application unusable */
  saveCentral( base:number | null, setup:CentralSetup, note:string, force:boolean ):Promise<Saved> {
    return this.putPromise( '/Setup/Central', { base, setup, note, force } ) ;
  }

  saveGatewayKey( gateway:string, key:string ):Promise<string> {
    return this.putPromise( '/Setup/GatewayKey', { gateway, key } ) ;
  }

  testGateway( gateway:string ):Promise<GatewayTest> {
    return this.postPromise( `/Setup/GatewayTest?gateway=${encodeURIComponent( gateway )}`, {}, true ) ;
  }

  getVersions( app:number | null ):Promise<Version[]> {
    return this.getPromise( app === null ? '/Setup/Central/Versions' : `/Setup/App/${app}/Versions` ) ;
  }

  getVersion( id:number ):Promise<Version> {
    return this.getPromise( `/Setup/Version/${id}` ) ;
  }

  findEvents( query:EventFilter & ListQuery ):Promise<Found<HubEvent>> {
    return this.getPromise( `/Setup/Event?${paramsOf( query )}` ) ;
  }

  getEventChoices():Promise<EventChoices> {
    return this.getPromise( '/Setup/Event/Choices' ) ;
  }

  /** @return How many there were */
  deleteEvents( filter:EventFilter ):Promise<number> {
    return this.deletePromise( `/Setup/Event?${paramsOf( filter )}` ) ;
  }

  getSettings():Promise<Setting[]> {
    return this.getPromise( '/NVPConfig/Hub' ) ;
  }

  saveSetting( name:string, value:string ):Promise<Setting> {
    return this.putPromise( `/NVPConfig/Hub/${name}`, { value } ) ;
  }

  // ---------------- Applications ----------------

  getApps():Promise<Application[]> {
    return this.getPromise( '/Setup/App' ) ;
  }

  getApp( id:number ):Promise<Application> {
    return this.getPromise( `/Setup/App/${id}` ) ;
  }

  addApp( name:string, bounds:Bounds ):Promise<number> {
    return this.postPromise( '/Setup/App', { name, bounds } ) ;
  }

  /** @return What is wrong with its routing now */
  changeApp( id:number, enabled:boolean, bounds:Bounds ):Promise<string[]> {
    return this.putPromise( `/Setup/App/${id}`, { enabled, bounds } ) ;
  }

  saveRouting( id:number, base:number | null, setup:AppSetup, note:string ):Promise<Saved> {
    return this.putPromise( `/Setup/App/${id}/Routing`, { base, setup, note } ) ;
  }

  getKeys( app:number ):Promise<AppKey[]> {
    return this.getPromise( `/Setup/App/${app}/Key` ) ;
  }

  addKey( app:number ):Promise<string> {
    return this.postPromise( `/Setup/App/${app}/Key` ) ;
  }

  revokeKey( app:number, key:number ):Promise<string> {
    return this.deletePromise( `/Setup/App/${app}/Key/${key}` ) ;
  }

  // ---------------- Control ----------------

  terminate( job:number ):Promise<string> {
    return this.postPromise( `/Control/Terminate/${job}` ) ;
  }

  cancel( job:number ):Promise<string> {
    return this.postPromise( `/Control/Cancel/${job}` ) ;
  }

  passThrough( model:string, on:boolean ):Promise<string> {
    return this.putPromise( '/Control/PassThrough', { model, on } ) ;
  }

  release( model:string ):Promise<string> {
    return this.postPromise( '/Control/Release', { model } ) ;
  }

  tryIt( app:number, request:unknown ):Promise<number> {
    return this.postPromise( `/Control/Try/${app}`, request ) ;
  }

  /** @return A ticket for one dictation, as this application would get it */
  async getTicket( app:number ):Promise<string> {
    const ticket = await this.postPromise<{ ticket:string }>( `/Control/Dictation/${app}` ) ;
    return ticket.ticket ;
  }

  getAnswer( app:number, job:number ):Promise<JobAnswer> {
    return this.getPromise( `/Control/Try/${app}/${job}?wait=20` ) ;
  }

  // ---------------- Audit ----------------

  findJobs( query:JobFilter & ListQuery ):Promise<Found<Job>> {
    return this.getPromise( `/Audit/Job?${paramsOf( query )}` ) ;
  }

  /** Returns after some seconds, also if it isn't done by then. */
  deleteJobs( filter:JobFilter ):Promise<Pruning> {
    return this.deletePromise( `/Audit/Job?${paramsOf( filter )}`, true ) ;
  }

  getAppNames():Promise<AppName[]> {
    return this.getPromise( '/Audit/App' ) ;
  }

  getJob( id:number ):Promise<JobDetail> {
    return this.getPromise( `/Audit/Job/${id}` ) ;
  }

  /** The files of a job, by their part, such as 'a1.sent'. */
  getContent( id:number ):Promise<Record<string, string>> {
    return this.getPromise( `/Audit/Content/${id}` ) ;
  }

  /** An image or a recording of a job, as it was sent. */
  async getFile( job:number, hash:string ):Promise<Blob> {
    const response = await fetch( this.imageUrl( job, hash ) ) ;
    if( !response.ok ) throw new Error( `The recording can't be read: HTTP ${response.status}` ) ;
    return response.blob() ;
  }

  imageUrl( job:number, hash:string ):string {
    return `${this.apiRoot}/Audit/Content/${job}/Image/${hash}` ;
  }

  zipUrl( job:number ):string {
    return `${this.apiRoot}/Audit/Content/${job}/Zip` ;
  }

  getStorage():Promise<StorageOverview> {
    return this.getPromise( '/Audit/Storage' ) ;
  }

  previewPruning( request:PruneRequest ):Promise<Size> {
    return this.postPromise( '/Prune/Preview', request ) ;
  }

  prune( request:PruneRequest ):Promise<string> {
    return this.postPromise( '/Prune', request ) ;
  }

  cancelPruning():Promise<string> {
    return this.deletePromise( '/Prune' ) ;
  }

  getUsage( from:string, to:string ):Promise<UsageReport> {
    return this.getPromise( `/Usage/Report?from=${from}&to=${to}` ) ;
  }

  liveUrl():string {
    return this.socketUrl( '/Live' ) ;
  }

  dictationUrl():string {
    return this.socketUrl( '/v1/Dictation/Live' ) ;
  }

  private socketUrl( path:string ):string {
    return `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}${this.apiRoot}${path}` ;
  }
}
