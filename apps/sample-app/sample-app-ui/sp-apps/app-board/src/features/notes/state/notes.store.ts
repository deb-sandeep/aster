import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert, choiceColumn, ClientDataStoreService, dateColumn, TableView, textColumn } from '@aster/client-core' ;
import { Note, NoteApiService } from '../api/note-api.service' ;

// The heading is shared by everybody who opens the board
const CLUSTER = 'board' ;
const HEADING_KEY = 'heading' ;
const DEFAULT_HEADING = 'Things to do' ;

@Injectable()
export class NotesStore {

  private api = inject( NoteApiService ) ;
  private clientData = inject( ClientDataStoreService ) ;
  private alerts = inject( Alert.AlertService ) ;

  private notes = signal<Note[]>( [] ) ;

  readonly heading = signal( DEFAULT_HEADING ) ;
  readonly hideDone = signal( false ) ;
  private shownNotes = computed(
    () => this.hideDone() ? this.notes().filter( n => !n.done ) : this.notes() ) ;

  readonly table = new TableView<Note>( () => this.shownNotes(), {
    text: textColumn( n => n.text ),
    author: choiceColumn( n => n.author ),
    added: dateColumn( n => n.createdAt ),
    done: dateColumn( n => n.doneAt ),
  } ) ;

  async load():Promise<void> {
    try {
      const [ notes, heading ] = await Promise.all( [
        this.api.getNotes(),
        this.clientData.getValue( 'shared', CLUSTER, HEADING_KEY, DEFAULT_HEADING ),
      ] ) ;
      this.notes.set( notes ) ;
      this.heading.set( heading ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  /** @return False if the note was refused, so that its text can be kept */
  async addNote( text:string ):Promise<boolean> {
    try {
      await this.api.addNote( text ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
      return false ;
    }
    await this.load() ;
    return true ;
  }

  async markDone( note:Note ):Promise<void> {
    try {
      await this.api.markDone( note.id ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load() ;
  }

  async saveHeading( heading:string ):Promise<void> {
    try {
      await this.clientData.put( 'shared', CLUSTER, HEADING_KEY, heading ) ;
      this.heading.set( heading ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }
}
