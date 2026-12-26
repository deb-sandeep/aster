import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { MailApiService, MailAttachment, MailDetail } from '../api/mail-api.service' ;

@Injectable()
export class MailStore {

  private api = inject( MailApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly detail = signal<MailDetail | null>( null ) ;

  async load( id:number ):Promise<void> {
    try {
      this.detail.set( await this.api.getMail( id ) ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  htmlUrl( id:number ):string {
    return this.api.htmlUrl( id ) ;
  }

  downloadUrl( id:number ):string {
    return this.api.downloadUrl( [ id ] ) ;
  }

  attachmentUrl( id:number, attachment:MailAttachment ):string {
    return this.api.attachmentUrl( id, attachment ) ;
  }

  resend( id:number ):Promise<boolean> {
    return this.act( () => this.api.resend( [ id ] ), 'A copy is queued' ) ;
  }

  delete( id:number ):Promise<boolean> {
    return this.act( () => this.api.delete( [ id ] ), 'Deleted' ) ;
  }

  private async act( action:() => Promise<void>, done:string ):Promise<boolean> {
    try {
      await action() ;
      this.alerts.success( done ) ;
      return true ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
      return false ;
    }
  }
}
