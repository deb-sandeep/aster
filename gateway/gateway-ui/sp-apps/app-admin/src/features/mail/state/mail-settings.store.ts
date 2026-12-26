import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { MailApiService, MailSettings } from '../api/mail-api.service' ;

@Injectable()
export class MailSettingsStore {

  private api = inject( MailApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  private saved = signal<MailSettings | null>( null ) ;
  readonly settings = signal<MailSettings | null>( null ) ;

  /** Whether the saved password doesn't fit any more. The server checks it too. */
  readonly needsPassword = computed( () => {
    const old = this.saved() ;
    const now = this.settings() ;
    if( !old || !now ) return false ;
    return !old.passwordSet || old.host !== now.host || old.port !== now.port ||
           old.security !== now.security || old.username !== now.username ;
  } ) ;

  async load():Promise<void> {
    try {
      this.show( await this.api.getSettings() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  change( part:Partial<MailSettings> ) {
    this.settings.update( s => s && ( { ...s, ...part } ) ) ;
  }

  async save():Promise<void> {
    const settings = this.settings() ;
    if( !settings ) return ;
    try {
      this.show( await this.api.saveSettings( settings ) ) ;
      this.alerts.success( 'Saved' ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async test():Promise<void> {
    const settings = this.settings() ;
    if( !settings ) return ;
    try {
      if( await this.api.testSettings( settings ) ) {
        this.alerts.success( `The mail server took a test mail for ${settings.recipient}` ) ;
      }
      else {
        this.alerts.warn( 'The settings look right, but nothing was sent: ' +
                          'mails go nowhere in development' ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  private show( settings:MailSettings ) {
    this.saved.set( settings ) ;
    this.settings.set( settings ) ;
  }
}
