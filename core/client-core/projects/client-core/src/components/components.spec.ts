import { Component, signal } from '@angular/core' ;
import { ComponentFixture, TestBed } from '@angular/core/testing' ;
import { DurationPipe } from '../pipes/duration.pipe' ;
import { getContrastingTextColor } from '../util/color-util' ;
import { Alert } from './alerts-display/alert.service' ;
import { AlertsDisplayComponent } from './alerts-display/alerts-display.component' ;
import { EditableInputComponent } from './editable-input/editable-input.component' ;
import { ModalDialogComponent } from './modal-dialog/modal-dialog.component' ;
import { ToolbarActionComponent } from './toolbar-action/toolbar-action.component' ;

@Component( {
  imports: [ AlertsDisplayComponent, EditableInputComponent,
             ModalDialogComponent, ToolbarActionComponent ],
  providers: [ Alert.AlertService ],
  template: `
    <button id="opener">Open</button>
    <toolbar-action name="Save" (action)="log( 'action' )"></toolbar-action>
    <toolbar-action type="checkbox" (toggled)="log( 'toggled ' + $event )"></toolbar-action>
    <alerts-display></alerts-display>
    <editable-input [target]="target()"
                    attribute="name"
                    (save)="log( 'save ' + $event.attributeValue )"></editable-input>
    <modal-dialog title="Edit"
                  [width]="size()"
                  [height]="size()"
                  [show]="show()"
                  (hide)="log( 'hide' ) ; show.set( false )">
      <input id="inside">
    </modal-dialog>
  `
} )
class HostComponent {
  target = signal( { name: 'old' } ) ;
  show = signal( false ) ;
  size = signal<number | null>( null ) ;
  events:string[] = [] ;
  log( e:string ) { this.events.push( e ) ; }
}

describe( 'components', () => {

  let fixture:ComponentFixture<HostComponent> ;
  let host:HostComponent ;
  let el:HTMLElement ;

  const find = <T extends HTMLElement>( selector:string ) => el.querySelector<T>( selector )! ;

  const press = ( target:HTMLElement, type:string, key:string, shiftKey = false ) => {
    target.dispatchEvent( new KeyboardEvent( type, {
      key,
      shiftKey,
      bubbles: true,
      cancelable: true,
    } ) ) ;
  } ;

  beforeEach( async () => {
    fixture = TestBed.createComponent( HostComponent ) ;
    host = fixture.componentInstance ;
    el = fixture.nativeElement ;
    document.body.appendChild( el ) ;
    await fixture.whenStable() ;
  } ) ;

  afterEach( () => el.remove() ) ;

  it( 'toolbar actions emit once', () => {
    find( 'toolbar-action button' ).click() ;
    find( 'toolbar-action input' ).click() ;
    expect( host.events ).toEqual( [ 'action', 'toggled true' ] ) ;
  } ) ;

  it( 'alerts show and close', async () => {
    const alerts = fixture.debugElement.injector.get( Alert.AlertService ) ;
    alerts.error( 'one' ) ;
    alerts.info( 'two' ) ;
    await fixture.whenStable() ;
    expect( find( '.alerts-container' ).textContent ).toContain( 'one' ) ;
    expect( find( 'ngb-alert' ).className ).toContain( 'alert-danger' ) ;

    alerts.removeAlert( alerts.alerts()[ 0 ].id ) ;
    await fixture.whenStable() ;
    expect( el.querySelectorAll( 'ngb-alert' ).length ).toBe( 1 ) ;
    expect( find( '.alerts-container' ).textContent ).toContain( 'two' ) ;
  } ) ;

  it( 'editable input saves on Enter and cancels on Escape', async () => {
    const edit = async ( text:string, key:string ) => {
      find( 'editable-input span' ).dispatchEvent( new Event( 'dblclick' ) ) ;
      await fixture.whenStable() ;
      const field = find<HTMLInputElement>( 'editable-input input' ) ;
      field.value = text ;
      press( field, 'keyup', key ) ;
      await fixture.whenStable() ;
    } ;
    await edit( 'dropped', 'Escape' ) ;
    await edit( 'new', 'Enter' ) ;
    expect( host.events ).toEqual( [ 'save new' ] ) ;
    expect( find( 'editable-input span' ).textContent ).toBe( 'old' ) ;

    host.target.set( { name: 'new' } ) ;
    await fixture.whenStable() ;
    expect( find( 'editable-input span' ).textContent ).toBe( 'new' ) ;
  } ) ;

  it( 'the dialog has the size of its content, unless one is given', async () => {
    host.show.set( true ) ;
    await fixture.whenStable() ;
    expect( find( '.dialog-stack' ).style.width ).toBe( '' ) ;
    expect( find( '[role=dialog]' ).style.height ).toBe( '' ) ;

    host.size.set( 300 ) ;
    await fixture.whenStable() ;
    expect( find( '.dialog-stack' ).style.width ).toBe( '300px' ) ;
    expect( find( '[role=dialog]' ).style.height ).toBe( '300px' ) ;
  } ) ;

  it( 'the dialog holds the focus, closes on Escape and gives the focus back', async () => {
    find( '#opener' ).focus() ;
    host.show.set( true ) ;
    await fixture.whenStable() ;
    const dialog = find( '[role=dialog]' ) ;
    expect( document.activeElement ).toBe( dialog ) ;

    const buttons = dialog.querySelectorAll( 'button' ) ;
    const last = buttons[ buttons.length - 1 ] ;
    press( dialog, 'keydown', 'Tab', true ) ;
    expect( document.activeElement ).toBe( last ) ;
    press( last, 'keydown', 'Tab' ) ;
    expect( document.activeElement ).toBe( buttons[ 0 ] ) ;

    // Where a click beside the dialog puts the focus
    const backdrop = find( '.modal-backdrop' ) ;
    expect( backdrop.tabIndex ).toBe( -1 ) ;
    backdrop.focus() ;
    press( backdrop, 'keydown', 'Tab', true ) ;
    expect( document.activeElement ).toBe( last ) ;

    press( backdrop, 'keydown', 'Escape' ) ;
    await fixture.whenStable() ;
    expect( host.events ).toEqual( [ 'hide' ] ) ;
    expect( find( '[role=dialog]' ) ).toBeNull() ;
    expect( document.activeElement ).toBe( find( '#opener' ) ) ;
  } ) ;

  it( 'formats durations and picks readable text colours', () => {
    const pipe = new DurationPipe() ;
    expect( [ 0, 61_000, 3_600_000, 59_999 ].map( m => pipe.transform( m ) ) )
      .toEqual( [ '00:00', '01:01', '01:00:00', '01:00' ] ) ;
    expect( getContrastingTextColor( '#ffffff' ) ).toBe( '#000000' ) ;
    expect( getContrastingTextColor( '#000080' ) ).toBe( '#ffffff' ) ;
    expect( getContrastingTextColor( null ) ).toBeNull() ;
  } ) ;
} ) ;
