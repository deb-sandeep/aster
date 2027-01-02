import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, ColumnHeaderComponent, Columns, numberColumn,
         PageTitleComponent, TableView, textColumn } from '@aster/client-core' ;
import { TierChartComponent } from '../../../shared/components/tier-chart.component' ;
import { count, dollars, seconds, textOf } from '../../../shared/entities/words' ;
import { Total, UsageStore } from '../state/usage.store' ;

const TOTALS:Columns<Total> = {
  name: textColumn( t => t.name ),
  requests: numberColumn( t => t.requests ),
  paid: numberColumn( t => t.paid ),
  failures: numberColumn( t => t.failures ),
  in: numberColumn( t => t.tokensIn ),
  out: numberColumn( t => t.tokensOut ),
  speech: numberColumn( t => t.audioMs, 'seconds', 1000 ),
  cost: numberColumn( t => t.cost, 'dollars' ),
} ;

/** What was used, what it cost, and why. */
@Component( {
  selector: 'usage-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, PageTitleComponent, RouterLink, TierChartComponent ],
  templateUrl: './usage-page.component.html'
} )
export class UsagePageComponent implements OnInit {

  protected store = inject( UsageStore ) ;

  protected whyPaid = new TableView( () => this.store.whyPaid(), {
    app: textColumn( w => w.app ),
    model: textColumn( w => w.model ),
    reason: textColumn( w => w.reason ),
    requests: numberColumn( w => w.requests ),
    cost: numberColumn( w => w.cost, 'dollars' ),
  } ) ;
  protected totals = [
    { title: 'Applications', table: new TableView( () => this.store.byApp(), TOTALS ) },
    { title: 'Purposes', table: new TableView( () => this.store.byPurpose(), TOTALS ) },
    { title: 'Models', table: new TableView( () => this.store.byModel(), TOTALS ) },
  ] ;

  protected readonly count = count ;
  protected readonly dollars = dollars ;
  protected readonly seconds = seconds ;
  protected readonly textOf = textOf ;

  ngOnInit() {
    this.store.load() ;
  }
}
