import { Component, inject, input } from '@angular/core' ;
import { RouterLink, RouterLinkActive } from '@angular/router' ;
import { Topic } from '../state/book' ;
import { DocsStore } from '../state/docs.store' ;

/** One level of the table of contents, with those below it. */
@Component( {
  selector: 'doc-tree',
  imports: [ RouterLink, RouterLinkActive ],
  templateUrl: './doc-tree.component.html',
  styleUrl: './doc-tree.component.css'
} )
export class DocTreeComponent {

  protected store = inject( DocsStore ) ;

  topics = input.required<Topic[]>() ;
}
