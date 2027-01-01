import { Component, inject, OnInit } from '@angular/core' ;
import { ActivatedRoute, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { AttemptsTableComponent } from '../../../shared/components/attempts-table.component' ;
import { ReplyViewComponent } from '../../../shared/components/reply-view/reply-view.component' ;
import { bytesText, whenText } from '../../../shared/entities/words' ;
import { JobStore } from '../state/job.store' ;

/** One job, from the question to the answer. */
@Component( {
  selector: 'job-page',
  imports: [ AlertsDisplayComponent, AttemptsTableComponent, PageTitleComponent, PageToolbarComponent, ReplyViewComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './job-page.component.html',
  styleUrl: './job-page.component.css'
} )
export class JobPageComponent implements OnInit {

  protected store = inject( JobStore ) ;
  private route = inject( ActivatedRoute ) ;

  protected readonly bytesText = bytesText ;
  protected readonly whenText = whenText ;

  ngOnInit() {
    this.route.paramMap.subscribe( params => this.store.load( Number( params.get( 'id' ) ) ) ) ;
  }

  protected reload() {
    this.store.load( this.store.detail()!.job.id ) ;
  }
}
