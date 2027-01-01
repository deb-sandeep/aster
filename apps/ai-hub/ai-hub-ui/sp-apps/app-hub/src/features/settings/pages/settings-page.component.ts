import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { ColumnHeaderComponent } from '../../../shared/components/column-header.component' ;
import { HubEvent, Setting } from '../../../shared/entities/hub' ;
import { textOf, whenText } from '../../../shared/entities/words' ;
import { choice, date, TableView, text } from '../../../shared/state/table-view' ;
import { SettingsStore } from '../state/settings.store' ;

@Component( {
  selector: 'settings-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, PageTitleComponent ],
  templateUrl: './settings-page.component.html'
} )
export class SettingsPageComponent implements OnInit {

  protected store = inject( SettingsStore ) ;

  protected settingTable = new TableView<Setting>( () => this.store.settings(), {
    name: text( s => s.description ),
    value: text( s => s.value ),
  } ) ;
  protected eventTable = new TableView<HubEvent>( () => this.store.events(), {
    at: date( e => e.at ),
    by: choice( e => e.loginName ),
    action: choice( e => this.words( e.action ) ),
    target: text( e => e.target ),
    detail: text( e => e.detail ),
  } ) ;

  protected readonly textOf = textOf ;
  protected readonly whenText = whenText ;

  ngOnInit() {
    this.store.load() ;
  }

  // SETUP_CHANGED becomes 'setup changed'
  protected words( action:string ):string {
    return action.toLowerCase().replaceAll( '_', ' ' ) ;
  }
}
