import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, choiceColumn, ColumnHeaderComponent, dateColumn,
         PageTitleComponent, TableView, textColumn } from '@aster/client-core' ;
import { HubEvent, Setting } from '../../../shared/entities/hub' ;
import { textOf, whenText } from '../../../shared/entities/words' ;
import { SettingsStore } from '../state/settings.store' ;

@Component( {
  selector: 'settings-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, PageTitleComponent ],
  templateUrl: './settings-page.component.html'
} )
export class SettingsPageComponent implements OnInit {

  protected store = inject( SettingsStore ) ;

  protected settingTable = new TableView<Setting>( () => this.store.settings(), {
    name: textColumn( s => s.description ),
    value: textColumn( s => s.value ),
  } ) ;
  protected eventTable = new TableView<HubEvent>( () => this.store.events(), {
    at: dateColumn( e => e.at ),
    by: choiceColumn( e => e.loginName ),
    action: choiceColumn( e => this.words( e.action ) ),
    target: textColumn( e => e.target ),
    detail: textColumn( e => e.detail ),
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
