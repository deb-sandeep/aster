import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type MailState = 'QUEUED' | 'SENDING' | 'SENT' | 'FAILED' ;
export type MailSecurity = 'STARTTLS' | 'TLS' ;

export interface Mail {
  id:number ;
  senderKind:'GATEWAY' | 'APP' | 'KEY' ;
  // ID of an application, or name of a key
  sender:string ;
  subject:string ;
  // Null until it is sent
  recipient:string | null ;
  sizeBytes:number ;
  attachments:number ;
  state:MailState ;
  attempts:number ;
  nextAttemptAt:string | null ;
  lastError:string | null ;
  resendOf:number | null ;
  createdAt:string ;
  sentAt:string | null ;
}

export interface MailPage {
  mails:Mail[] ;
  page:number ;
  totalPages:number ;
  totalMails:number ;
  senders:string[] ;
  // Whether mails are sent at the moment
  ready:boolean ;
  // False in development, where mails go nowhere
  delivered:boolean ;
}

export interface MailAttachment {
  number:number ;
  name:string ;
  contentType:string ;
  sizeBytes:number ;
}

export interface MailDetail {
  mail:Mail ;
  // Null if the content is gone
  text:string | null ;
  hasHtml:boolean ;
  attachments:MailAttachment[] ;
}

export interface MailSettings {
  enabled:boolean ;
  host:string ;
  port:number ;
  security:MailSecurity ;
  username:string ;
  // Only sent, never received. Null keeps the one that is saved
  password:string | null ;
  passwordSet:boolean ;
  from:string | null ;
  fromName:string | null ;
  recipient:string ;
  publicUrl:string | null ;
  alertsEnabled:boolean ;
  keepDays:number ;
}

export interface MailKey {
  id:number ;
  name:string ;
  createdAt:string ;
  lastUsedAt:string | null ;
  revokedAt:string | null ;
}

/** Empty parts match everything. The dates are days, both included. */
export interface MailFilter {
  sender:string ;
  state:string ;
  text:string ;
  from:string ;
  to:string ;
}

@Injectable( {
  providedIn: 'root'
} )
export class MailApiService extends RemoteService {

  search( filter:MailFilter, page:number ):Promise<MailPage> {
    const params = new URLSearchParams( { page: String( page ) } ) ;
    for( const name of [ 'sender', 'state', 'text' ] as const ) {
      if( filter[ name ].trim() ) params.set( name, filter[ name ].trim() ) ;
    }
    if( filter.from ) params.set( 'from', this.beginningOf( filter.from, 0 ) ) ;
    if( filter.to ) params.set( 'to', this.beginningOf( filter.to, 1 ) ) ;
    return this.getPromise( `/Admin/Mail?${params}` ) ;
  }

  getMail( id:number ):Promise<MailDetail> {
    return this.getPromise( `/Admin/Mail/${id}` ) ;
  }

  /** Addresses for the browser itself, which sends the session along. */
  htmlUrl( id:number ):string {
    return `${this.apiRoot}/Admin/Mail/${id}/Html` ;
  }

  attachmentUrl( id:number, attachment:MailAttachment ):string {
    return `${this.apiRoot}/Admin/Mail/${id}/Attachment/${attachment.number}` ;
  }

  downloadUrl( ids:number[] ):string {
    return `${this.apiRoot}/Admin/Mail/Download?ids=${ids.join( ',' )}` ;
  }

  resend( ids:number[] ):Promise<void> {
    return this.postPromise( '/Admin/Mail/Resend', { ids }, true ) ;
  }

  delete( ids:number[] ):Promise<void> {
    return this.postPromise( '/Admin/Mail/Delete', { ids }, true ) ;
  }

  getSettings():Promise<MailSettings> {
    return this.getPromise( '/Admin/Mail/Settings' ) ;
  }

  saveSettings( settings:MailSettings ):Promise<MailSettings> {
    return this.putPromise( '/Admin/Mail/Settings', settings, true ) ;
  }

  /** Resolves to whether a mail really went out: not in development. */
  testSettings( settings:MailSettings ):Promise<boolean> {
    return this.postPromise( '/Admin/Mail/Settings/Test', settings, true ) ;
  }

  getKeys():Promise<MailKey[]> {
    return this.getPromise( '/Admin/Mail/Key' ) ;
  }

  createKey( name:string ):Promise<{ id:number, key:string }> {
    return this.postPromise( '/Admin/Mail/Key', { name }, true ) ;
  }

  revokeKey( id:number ):Promise<void> {
    return this.deletePromise( `/Admin/Mail/Key/${id}`, true ) ;
  }

  // In the time zone of the browser, like the times that are shown
  private beginningOf( day:string, daysLater:number ):string {
    const [ year, month, date ] = day.split( '-' ).map( Number ) ;
    return new Date( year, month - 1, date + daysLater ).toISOString() ;
  }
}
