import { NgTemplateOutlet } from '@angular/common' ;
import { Component, inject, OnDestroy, OnInit } from '@angular/core' ;
import { NgbAccordionModule } from '@ng-bootstrap/ng-bootstrap' ;
import { Problem } from '../api/launchpad-api.service' ;
import { LaunchpadStore } from '../state/launchpad.store' ;

const PROBLEM_TEXTS:Record<Problem, string> = {
  DOWN: 'Down',
  JOB_FAILED: 'Job failed',
  JOB_OVERDUE: 'Job overdue',
  STOPPED: 'Stopped',
  STARTING: 'Starting',
} ;

@Component( {
  selector: 'launchpad-page',
  imports: [ NgbAccordionModule, NgTemplateOutlet ],
  templateUrl: './launchpad-page.component.html',
  styleUrl: './launchpad-page.component.css'
} )
export class LaunchpadPageComponent implements OnInit, OnDestroy {

  protected store = inject( LaunchpadStore ) ;

  ngOnInit() {
    this.store.open() ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }

  protected textOf( problem:Problem ):string {
    return PROBLEM_TEXTS[ problem ] ;
  }
}
