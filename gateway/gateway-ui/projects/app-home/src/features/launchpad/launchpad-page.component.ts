import { Component, inject, OnDestroy, OnInit } from '@angular/core' ;
import { NgbAccordionModule } from '@ng-bootstrap/ng-bootstrap' ;
import { Problem } from './launchpad-api.service' ;
import { LaunchpadStore } from './launchpad.store' ;

const PROBLEM_TEXTS:Record<Problem, string> = {
  DOWN: 'Down',
  JOB_FAILED: 'Job failed',
  JOB_OVERDUE: 'Job overdue',
} ;

@Component( {
  selector: 'launchpad-page',
  imports: [ NgbAccordionModule ],
  templateUrl: './launchpad-page.component.html',
  styleUrl: './launchpad-page.component.css'
} )
export class LaunchpadPageComponent implements OnInit, OnDestroy {

  protected store = inject( LaunchpadStore ) ;
  protected problemTexts = PROBLEM_TEXTS ;

  ngOnInit() {
    this.store.open() ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }
}
