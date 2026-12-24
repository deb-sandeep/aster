import { Component, computed, effect, ElementRef, input, model, output, viewChild } from '@angular/core' ;

const FOCUSABLE = 'a[href], button:not(:disabled), input:not(:disabled), ' +
                  'select:not(:disabled), textarea:not(:disabled), ' +
                  '[tabindex]:not([tabindex="-1"])' ;

/**
 * The parent owns 'show': hide and confirm only ask it to close the dialog.
 * Escape counts as Cancel. While the dialog is open, the Tab key stays inside
 * it, and afterwards the focus returns to where it was.
 */
@Component( {
  selector: 'modal-dialog',
  templateUrl: './modal-dialog.component.html',
  styleUrl: './modal-dialog.component.css'
} )
export class ModalDialogComponent {

  title = input.required<string>() ;
  width = input( 500 ) ; // In pixels
  height = input( 500 ) ; // In pixels
  show = input.required<boolean>() ;
  hideFooter = input( false ) ;
  messages = model<string[]>( [] ) ;

  hide = output<boolean>() ;
  confirm = output<boolean>() ;

  private dialog = viewChild<ElementRef<HTMLElement>>( 'dialog' ) ;

  constructor() {
    effect( onCleanup => {
      const dialog = this.dialog()?.nativeElement ;
      if( !dialog ) return ;

      const previous = document.activeElement as HTMLElement | null ;
      dialog.focus() ;
      onCleanup( () => previous?.focus() ) ;
    } ) ;
  }

  protected dialogStyle = computed( () => ( {
    top: `calc( 50dvh - ${this.height()}px/2)`,
    left: `calc( 50dvw - ${this.width()}px/2)`,
    height: `${this.height()}px`,
    width: `${this.width()}px`,
  } ) ) ;

  // Placed below the dialog
  protected messagesStyle = computed( () => ( {
    top: `calc( 50dvh + ${this.height()}px/2)`,
    left: `calc( 50dvw - ${this.width()}px/2)`,
    height: '150px',
    width: `${this.width()}px`,
  } ) ) ;

  protected cancel( event:Event ) {
    event.stopPropagation() ;
    this.hide.emit( true ) ;
  }

  protected keepFocusInside( event:Event, backwards:boolean ) {
    const backdrop = event.currentTarget as HTMLElement ;
    const items = Array.from( backdrop.querySelectorAll<HTMLElement>( FOCUSABLE ) ) ;
    if( items.length === 0 ) return ;

    const first = items[ 0 ] ;
    const last = items[ items.length - 1 ] ;
    const active = document.activeElement as HTMLElement ;
    const isBetween = !items.includes( active ) ;

    if( backwards && ( active === first || isBetween ) ) {
      event.preventDefault() ;
      last.focus() ;
    }
    else if( !backwards && active === last ) {
      event.preventDefault() ;
      first.focus() ;
    }
  }

  protected getMsgIconClass( msg:string ) {
    if( msg.startsWith( 'ERROR' ) ) {
      return 'bi-exclamation-octagon' ;
    }
    else if( msg.startsWith( 'WARN' ) ) {
      return 'bi-exclamation-triangle' ;
    }
    return 'bi-info-circle' ;
  }

  protected getMsgClass( msg:string ) {
    if( msg.startsWith( 'ERROR' ) ) {
      return 'error-msg' ;
    }
    else if( msg.startsWith( 'WARN' ) ) {
      return 'warning-msg' ;
    }
    return 'info-msg' ;
  }
}
