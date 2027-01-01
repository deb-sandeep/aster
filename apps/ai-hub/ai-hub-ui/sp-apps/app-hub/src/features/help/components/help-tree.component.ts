import { Component, inject, input } from '@angular/core' ;
import { RouterLink, RouterLinkActive } from '@angular/router' ;
import { Topic } from '../state/book' ;
import { HelpStore } from '../state/help.store' ;

/** One level of the table of contents, with those below it. */
@Component( {
  selector: 'help-tree',
  imports: [ RouterLink, RouterLinkActive ],
  templateUrl: './help-tree.component.html',
  styleUrl: './help-tree.component.css'
} )
export class HelpTreeComponent {

  protected store = inject( HelpStore ) ;

  topics = input.required<Topic[]>() ;
}
