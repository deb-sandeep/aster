import { DatePipe } from '@angular/common' ;
import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { TimelineComponent, TimeScaleComponent } from '../../../shared/components/timeline.component' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { daysText, dayText } from '../../../shared/entities/day' ;
import { packText, stockText } from '../../../shared/entities/form' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { OverviewStore } from '../state/overview.store' ;

@Component( {
  selector: 'overview-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, DatePipe, PageTitleComponent, PageToolbarComponent,
             RouterLink, TimelineComponent, TimeScaleComponent, ToolbarActionComponent ],
  templateUrl: './overview-page.component.html',
  styleUrl: './overview-page.component.css'
} )
export class OverviewPageComponent implements OnInit {

  protected store = inject( OverviewStore ) ;

  protected readonly packText = packText ;
  protected readonly stockText = stockText ;
  protected readonly daysText = daysText ;

  ngOnInit() {
    this.store.load() ;
  }

  protected onTheWayText( medicine:Medicine ):string {
    return `${stockText( medicine.onTheWay, medicine )} on the way, ` +
           `expected on ${dayText( medicine.nextArrival )}` ;
  }
}
