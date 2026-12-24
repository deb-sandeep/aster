import { booleanAttribute, Component, input, output } from '@angular/core' ;

// Named, not written out below: TypeScript lists an unnamed union in varying
// order, and the packed library must come out the same every time.
export type ToolbarActionType = 'button' | 'checkbox' | 'spacer' ;
export type ToolbarActionStyle = 'primary' | 'secondary' | 'success' | 'danger' |
                                 'warning' | 'info' | 'light' | 'dark' ;

@Component( {
  selector: 'toolbar-action',
  templateUrl: './toolbar-action.component.html',
  styleUrl: './toolbar-action.component.css'
} )
export class ToolbarActionComponent {

  type = input<ToolbarActionType>( 'button' ) ;
  icon = input<string | null>( null ) ;
  name = input( '' ) ;
  disabled = input( false, { transform: booleanAttribute } ) ;
  // Not 'style', which Angular takes for the HTML attribute
  bsStyle = input<ToolbarActionStyle>( 'secondary' ) ;

  // Not 'click' and 'change': the browser's events of those names would
  // reach the parent as well.
  action = output<void>() ;
  toggled = output<boolean>() ;

  protected checkboxClicked( event:Event ) {
    this.toggled.emit( ( event.target as HTMLInputElement ).checked ) ;
  }
}
