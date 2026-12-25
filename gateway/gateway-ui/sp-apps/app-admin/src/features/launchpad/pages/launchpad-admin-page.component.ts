import { Component, computed, inject, OnInit, signal } from '@angular/core' ;
import { AlertsDisplayComponent, ModalDialogComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ItemButtonsComponent } from '../components/item-buttons.component' ;
import { Link, LinkAccess, Tile } from '../api/launchpad-admin-api.service' ;
import { LaunchpadAdminStore } from '../state/launchpad-admin.store' ;

const NEW_LINK:Link = {
  id: null,
  section: '',
  group: null,
  name: '',
  icon: 'box-arrow-up-right',
  color: '#c7f3fd',
  url: 'http://',
  access: 'open',
  healthUrl: null,
} ;

@Component( {
  selector: 'launchpad-admin-page',
  imports: [ AlertsDisplayComponent, ItemButtonsComponent, ModalDialogComponent, PageTitleComponent,
             PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './launchpad-admin-page.component.html',
  styleUrl: './launchpad-admin-page.component.css'
} )
export class LaunchpadAdminPageComponent implements OnInit {

  protected store = inject( LaunchpadAdminStore ) ;

  // The link in the dialog
  protected editing = signal<Link | null>( null ) ;
  protected deleting = signal<Link | null>( null ) ;
  protected messages = signal<string[]>( [] ) ;

  // In the section of the link in the dialog
  protected groups = computed( () => {
    const section = this.editing()?.section ;
    const names = this.store.links().filter( l => l.section === section && l.group )
                                    .map( l => l.group! ) ;
    return [ ...new Set( names ) ] ;
  } ) ;

  ngOnInit() {
    this.store.load() ;
  }

  protected edit( link:Link = NEW_LINK ) {
    this.messages.set( [] ) ;
    this.editing.set( { ...link } ) ;
  }

  protected change( part:Partial<Link> ) {
    this.editing.update( link => link && { ...link, ...part } ) ;
  }

  protected async save( link:Link ) {
    try {
      await this.store.saveLink( link ) ;
      this.editing.set( null ) ;
    }
    catch( e ) {
      this.messages.set( [ `ERROR: ${e}` ] ) ;
    }
  }

  protected delete( link:Link ) {
    this.deleting.set( null ) ;
    this.store.deleteLink( link ) ;
  }

  protected whoSees( tile:Tile ):string {
    const roles = tile.access.filter( a => a.startsWith( 'role:' ) ).map( a => a.substring( 5 ) ) ;
    if( roles.length > 0 ) return `Role ${[ ...new Set( roles ) ].join( ' and ' )}` ;
    return tile.access.includes( 'login' ) ? 'Logged-in users' : 'Everyone' ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }

  protected accessOf( event:Event ):LinkAccess {
    return this.valueOf( event ) as LinkAccess ;
  }
}
