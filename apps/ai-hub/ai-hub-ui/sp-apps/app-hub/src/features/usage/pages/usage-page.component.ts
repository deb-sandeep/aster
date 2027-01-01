import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent } from '@aster/client-core' ;
import { TierChartComponent } from '../../../shared/components/tier-chart.component' ;
import { count, dollars, textOf } from '../../../shared/entities/words' ;
import { UsageStore } from '../state/usage.store' ;

/** What was used, what it cost, and why. */
@Component( {
  selector: 'usage-page',
  imports: [ AlertsDisplayComponent, PageTitleComponent, RouterLink, TierChartComponent ],
  templateUrl: './usage-page.component.html'
} )
export class UsagePageComponent implements OnInit {

  protected store = inject( UsageStore ) ;

  protected readonly count = count ;
  protected readonly dollars = dollars ;
  protected readonly textOf = textOf ;

  ngOnInit() {
    this.store.load() ;
  }
}
