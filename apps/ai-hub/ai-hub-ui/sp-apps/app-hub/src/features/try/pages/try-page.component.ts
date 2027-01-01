import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { AttemptsTableComponent } from '../../../shared/components/attempts-table.component' ;
import { ReplyViewComponent } from '../../../shared/components/reply-view/reply-view.component' ;
import { dollars, seconds, textOf } from '../../../shared/entities/words' ;
import { TryStore } from '../state/try.store' ;

/** Asks as an application would, and shows the way to the answer. */
@Component( {
  selector: 'try-page',
  imports: [ AlertsDisplayComponent, AttemptsTableComponent, PageTitleComponent, ReplyViewComponent, RouterLink ],
  templateUrl: './try-page.component.html',
  styleUrl: './try-page.component.css'
} )
export class TryPageComponent implements OnInit {

  protected store = inject( TryStore ) ;

  protected readonly dollars = dollars ;
  protected readonly seconds = seconds ;
  protected readonly textOf = textOf ;

  ngOnInit() {
    this.store.load() ;
  }

  protected filesOf( event:Event ):FileList | null {
    return ( event.target as HTMLInputElement ).files ;
  }
}
