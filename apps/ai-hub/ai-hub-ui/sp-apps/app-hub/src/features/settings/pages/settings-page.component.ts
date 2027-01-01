import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { textOf, whenText } from '../../../shared/entities/words' ;
import { SettingsStore } from '../state/settings.store' ;

@Component( {
  selector: 'settings-page',
  imports: [ AlertsDisplayComponent, PageTitleComponent ],
  templateUrl: './settings-page.component.html'
} )
export class SettingsPageComponent implements OnInit {

  protected store = inject( SettingsStore ) ;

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
