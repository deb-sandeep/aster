import { DatePipe } from '@angular/common' ;
import { Component, computed, inject, OnInit, signal } from '@angular/core' ;
import { AlertsDisplayComponent, EditableInputComponent, PageTitleComponent,
         PageToolbarComponent, SessionService, ToolbarActionComponent } from '@aster/client-core' ;
import { NotesStore } from '../state/notes.store' ;

@Component( {
  selector: 'notes-page',
  imports: [ AlertsDisplayComponent, DatePipe, EditableInputComponent, PageTitleComponent,
             PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './notes-page.component.html',
  styleUrl: './notes-page.component.css'
} )
export class NotesPageComponent implements OnInit {

  protected store = inject( NotesStore ) ;

  protected isOperator = inject( SessionService ).hasRole( 'operator' ) ;
  protected headingTarget = computed( () => ( { heading: this.store.heading() } ) ) ;
  protected newText = signal( '' ) ;

  ngOnInit() {
    this.store.load() ;
  }

  protected async add( event:Event ) {
    // The browser would send the form itself
    event.preventDefault() ;
    if( await this.store.addNote( this.newText() ) ) {
      this.newText.set( '' ) ;
    }
  }
}
