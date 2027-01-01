import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, EditableInputComponent,
         PageTitleComponent, PageToolbarComponent, SessionService,
         ToolbarActionComponent } from '@aster/client-core' ;
import { SettingsStore } from '../state/settings.store' ;

@Component( {
  selector: 'settings-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, EditableInputComponent,
             PageTitleComponent, PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './settings-page.component.html',
  styleUrl: './settings-page.component.css'
} )
export class SettingsPageComponent implements OnInit {

  protected store = inject( SettingsStore ) ;
  protected isOperator = inject( SessionService ).hasRole( 'operator' ) ;

  ngOnInit() {
    this.store.load() ;
  }
}
