import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { MailApiService, MailKey } from '../api/mail-api.service' ;

@Injectable()
export class MailKeysStore {

  private api = inject( MailApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly keys = signal<MailKey[]>( [] ) ;

  async load():Promise<void> {
    try {
      this.keys.set( await this.api.getKeys() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  /**
   * Rejects if the key can't be created.
   *
   * @return The key, which can't be asked for again
   */
  async create( name:string ):Promise<string> {
    const created = await this.api.createKey( name ) ;
    await this.load() ;
    return created.key ;
  }

  async revoke( key:MailKey ):Promise<void> {
    try {
      await this.api.revokeKey( key.id ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load() ;
  }
}
