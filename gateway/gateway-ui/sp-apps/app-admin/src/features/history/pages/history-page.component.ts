import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { HistoryStore, NO_FILTER } from '../state/history.store' ;

@Component( {
  selector: 'history-page',
  imports: [ AlertsDisplayComponent, DatePipe, PageTitleComponent, PageToolbarComponent,
             ToolbarActionComponent ],
  templateUrl: './history-page.component.html',
  styleUrl: './history-page.component.css'
} )
export class HistoryPageComponent implements OnInit {

  protected store = inject( HistoryStore ) ;

  ngOnInit() {
    this.store.open() ;
  }

  protected showAll() {
    this.store.change( NO_FILTER ) ;
  }

  /** 'NEW_VERSION' becomes 'New version'. */
  protected textOf( code:string ):string {
    const text = code.toLowerCase().replaceAll( '_', ' ' ) ;
    return text.charAt( 0 ).toUpperCase() + text.substring( 1 ) ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement ).value ;
  }
}
