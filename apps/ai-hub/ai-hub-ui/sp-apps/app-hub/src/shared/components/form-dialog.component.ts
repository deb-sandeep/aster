import { Component, computed, input, OnInit, output, signal } from '@angular/core' ;
import { ModalDialogComponent, RemoteError } from '@aster/client-core' ;
import { isChecked, textOf } from '../entities/words' ;
import { OrderListComponent } from './order-list.component' ;

export interface Option {
  id:string ;
  label:string ;
  // Why it can't be used now, if that is so
  inactive?:string | null ;
}

/** One field of a form. A number that isn't required is null when it is empty. */
export interface Field {
  name:string ;
  label:string ;
  type:'text' | 'password' | 'number' | 'check' | 'select' | 'names' | 'json' ;
  hint?:string ;
  required?:boolean ;
  options?:Option[] ;
  // Begins a part of the form
  heading?:string ;
}

export type FormValue = Record<string, unknown> ;

/** The server lists each mistake in a configuration. */
function problemsOf( e:unknown ):string[] {
  if( e instanceof RemoteError && Array.isArray( e.data ) ) return e.data as string[] ;
  return [ e instanceof Error ? e.message : String( e ) ] ;
}

/** Edits the values of a few fields. Create it only while it is open. */
@Component( {
  selector: 'form-dialog',
  imports: [ ModalDialogComponent, OrderListComponent ],
  templateUrl: './form-dialog.component.html',
  styleUrl: './dialog.css'
} )
export class FormDialogComponent implements OnInit {

  title = input.required<string>() ;
  fields = input.required<Field[]>() ;
  value = input.required<FormValue>() ;
  action = input( 'Save' ) ;
  width = input( 560 ) ;
  // Does the saving. What it throws is shown, and the dialog stays open
  save = input.required<( value:FormValue ) => Promise<void>>() ;

  closed = output<void>() ;

  protected messages = signal<string[]>( [] ) ;
  protected current = signal<FormValue>( {} ) ;
  protected names = computed( () => ( field:Field ) => ( this.current()[ field.name ] as string[] | null ) ?? [] ) ;
  private isSaving = false ;

  protected readonly textOf = textOf ;
  protected readonly isChecked = isChecked ;

  ngOnInit() {
    this.current.set( this.value() ) ;
  }

  protected set( name:string, value:unknown ) {
    this.current.update( v => ( { ...v, [ name ]: value } ) ) ;
  }

  protected setNumber( name:string, event:Event ) {
    const text = textOf( event ).trim() ;
    this.set( name, text === '' ? null : Number( text ) ) ;
  }

  protected async confirm() {
    const missing = this.fields().filter( f => f.required && this.isEmpty( this.current()[ f.name ] ) ) ;
    if( missing.length > 0 ) {
      this.messages.set( missing.map( f => `ERROR: ${f.label} is missing` ) ) ;
      return ;
    }
    if( this.isSaving ) return ;
    this.isSaving = true ;
    try {
      await this.save()( this.current() ) ;
      this.closed.emit() ;
    }
    catch( e ) {
      this.messages.set( problemsOf( e ).map( p => `ERROR: ${p}` ) ) ;
    }
    finally {
      this.isSaving = false ;
    }
  }

  private isEmpty( value:unknown ):boolean {
    return value === null || value === undefined || value === '' ;
  }
}
