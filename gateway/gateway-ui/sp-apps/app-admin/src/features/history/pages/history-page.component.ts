import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, PageTitleComponent,
         PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { HistoryStore, textOf } from '../state/history.store' ;

@Component( {
  selector: 'history-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, DatePipe,
             PageTitleComponent, PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './history-page.component.html',
  styleUrl: './history-page.component.css'
} )
export class HistoryPageComponent implements OnInit {

  protected store = inject( HistoryStore ) ;
  protected textOf = textOf ;

  ngOnInit() {
    this.store.open() ;
  }
}
