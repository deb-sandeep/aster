import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { ColumnHeaderComponent } from '../../../shared/components/column-header.component' ;
import { TierChartComponent } from '../../../shared/components/tier-chart.component' ;
import { count, dollars, textOf } from '../../../shared/entities/words' ;
import { Columns, number, TableView, text } from '../../../shared/state/table-view' ;
import { Total, UsageStore } from '../state/usage.store' ;

const TOTALS:Columns<Total> = {
  name: text( t => t.name ),
  requests: number( t => t.requests ),
  paid: number( t => t.paid ),
  failures: number( t => t.failures ),
  in: number( t => t.tokensIn ),
  out: number( t => t.tokensOut ),
  cost: number( t => t.cost, 'dollars' ),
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
    app: text( w => w.app ),
    model: text( w => w.model ),
    reason: text( w => w.reason ),
    requests: number( w => w.requests ),
    cost: number( w => w.cost, 'dollars' ),
  } ) ;
  protected totals = [
    { title: 'Applications', table: new TableView( () => this.store.byApp(), TOTALS ) },
    { title: 'Purposes', table: new TableView( () => this.store.byPurpose(), TOTALS ) },
    { title: 'Models', table: new TableView( () => this.store.byModel(), TOTALS ) },
  ] ;

  protected readonly count = count ;
  protected readonly dollars = dollars ;
  protected readonly textOf = textOf ;

  ngOnInit() {
    this.store.load() ;
  }
}
