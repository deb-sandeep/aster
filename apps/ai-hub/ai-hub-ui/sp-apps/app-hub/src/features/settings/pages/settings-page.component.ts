import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, PageTitleComponent,
         TableView, textColumn } from '@aster/client-core' ;
import { Setting } from '../../../shared/entities/hub' ;
import { textOf } from '../../../shared/entities/words' ;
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

  protected readonly textOf = textOf ;

  ngOnInit() {
    this.store.load() ;
  }
}
