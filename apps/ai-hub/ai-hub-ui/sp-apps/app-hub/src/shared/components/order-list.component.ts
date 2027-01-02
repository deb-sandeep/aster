import { Component, computed, input, output } from '@angular/core' ;
import { textOf } from '../entities/words' ;
import { Option } from './form-dialog.component' ;
import { ReferenceNameComponent } from './reference-name.component' ;

/** Names in an order that matters, such as the fallbacks of a model. */
@Component( {
  selector: 'order-list',
  imports: [ ReferenceNameComponent ],
  template: `
    @for( name of names(); track name ) {
      <span class="name">
        {{ $index + 1 }}.
        <reference-name [name]="name"
                        [inactive]="reasons()[ name ] ?? null"></reference-name>
        @if( $index > 0 ) {
          <button type="button"
                  title="Earlier"
                  [attr.aria-label]="'Move ' + name + ' earlier'"
                  (click)="moveUp( $index )">
            <i class="bi bi-arrow-left"></i>
          </button>
        }
        <button type="button"
                title="Remove"
                [attr.aria-label]="'Remove ' + name"
                (click)="remove( name )">
          <i class="bi bi-x"></i>
        </button>
      </span>
    }
    @if( left().length > 0 ) {
      <select class="form-select form-select-sm"
              [attr.aria-label]="'Add to ' + label()"
              (change)="add( $event )">
        <option value="">Add…</option>
        @for( o of left(); track o.id ) {
          <option [value]="o.id">{{ o.label }}{{ o.inactive ? ' (not active)' : '' }}</option>
        }
      </select>
    }
  `,
  styles: `
    :host {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: 4px;
    }
    .name {
        padding: 1px 6px;
        border: 1px solid #ccc;
        border-radius: 3px;
        background-color: white;
    }
    button {
        padding: 0 2px;
        border: none;
        background: none;
    }
    select {
        width: 110px;
        font-size: 12px;
    }
  `
} )
export class OrderListComponent {

  label = input.required<string>() ;
  names = input.required<string[]>() ;
  options = input.required<Option[]>() ;

  changed = output<string[]>() ;

  protected left = computed( () => this.options().filter( o => !this.names().includes( o.id ) ) ) ;
  protected reasons = computed<Record<string, string | null | undefined>>(
    () => Object.fromEntries( this.options().map( o => [ o.id, o.inactive ] ) ) ) ;

  protected add( event:Event ) {
    const name = textOf( event ) ;
    if( name ) {
      this.changed.emit( [ ...this.names(), name ] ) ;
    }
    ( event.target as HTMLSelectElement ).value = '' ;
  }

  protected remove( name:string ) {
    this.changed.emit( this.names().filter( n => n !== name ) ) ;
  }

  protected moveUp( index:number ) {
    const names = [ ...this.names() ] ;
    [ names[ index - 1 ], names[ index ] ] = [ names[ index ], names[ index - 1 ] ] ;
    this.changed.emit( names ) ;
  }
}
