import { Component, computed, input, output, signal } from '@angular/core' ;

export class EditableAttributeSaveEvent {
  constructor( public target:any,
               public attributeName:string,
               public attributeValue:string ) {}
}

/**
 * Text that turns into an input on a double click. Enter saves; Escape or
 * leaving the field cancels. The text shows the new value once the parent
 * passes a new target: a value changed inside the old one isn't noticed.
 */
@Component( {
  selector: 'editable-input',
  styles: `
      input[type="text"] {
          width: 100%;
          background-color: rgba(173, 206, 255, 0.33);
          border-width: 1px;
          border-color: rgba(173, 206, 255);
      }
  `,
  template: `
    @if( isBeingEdited() ) {
      <input #field
             type="text"
             [value]="value()"
             (keyup.enter)="saveEdit( field.value )"
             (keyup.escape)="isBeingEdited.set( false )"
             (blur)="isBeingEdited.set( false )">
    }
    @else {
      <span (dblclick)="isBeingEdited.set( true )">{{ value() }}</span>
    }
  `
} )
export class EditableInputComponent {

  target = input<any>( {} ) ;
  attribute = input( '' ) ;

  save = output<EditableAttributeSaveEvent>() ;

  protected value = computed( () => this.target()[ this.attribute() ] ?? '' ) ;
  protected isBeingEdited = signal( false ) ;

  protected saveEdit( editedValue:string ) {
    this.isBeingEdited.set( false ) ;
    this.save.emit( new EditableAttributeSaveEvent( this.target(),
                                                    this.attribute(),
                                                    editedValue ) ) ;
  }
}
