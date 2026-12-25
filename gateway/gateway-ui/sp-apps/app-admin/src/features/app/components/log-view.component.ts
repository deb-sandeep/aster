import { Component, effect, ElementRef, inject, input, OnDestroy, OnInit, signal, untracked,
         viewChild } from '@angular/core' ;
import { ModalDialogComponent } from '@aster/client-core' ;
import { Level } from '../api/log-api.service' ;
import { LogStore } from '../state/log.store' ;

@Component( {
  selector: 'log-view',
  imports: [ ModalDialogComponent ],
  providers: [ LogStore ],
  templateUrl: './log-view.component.html',
  styleUrl: './log-view.component.css'
} )
export class LogViewComponent implements OnInit, OnDestroy {

  appId = input.required<string>() ;

  protected store = inject( LogStore ) ;
  protected text = signal( '' ) ;
  protected cleaning = signal( false ) ;

  private lines = viewChild<ElementRef<HTMLElement>>( 'lines' ) ;
  // Whoever has scrolled up is reading, and isn't taken back to the end
  private isAtEnd = true ;
  private heightBefore = 0 ;

  constructor() {
    effect( () => {
      this.store.entries() ;
      const lines = this.lines()?.nativeElement ;
      if( !lines ) return ;

      untracked( () => requestAnimationFrame( () => {
        if( this.heightBefore > 0 ) {
          // Earlier entries were added above: what was visible stays where it is
          lines.scrollTop += lines.scrollHeight - this.heightBefore ;
          this.heightBefore = 0 ;
        }
        else if( this.isAtEnd ) {
          lines.scrollTop = lines.scrollHeight ;
        }
      } ) ) ;
    } ) ;
  }

  ngOnInit() {
    this.store.open( this.appId() ) ;
  }

  ngOnDestroy() {
    this.store.close() ;
  }

  protected scrolled( event:Event ) {
    const lines = event.target as HTMLElement ;
    this.isAtEnd = lines.scrollHeight - lines.scrollTop - lines.clientHeight < 30 ;
  }

  protected show( event:Event ) {
    this.isAtEnd = true ;
    this.store.show( this.valueOf( event ) ) ;
  }

  protected setLevel( event:Event ) {
    this.isAtEnd = true ;
    this.store.setLevel( ( this.valueOf( event ) || null ) as Level | null ) ;
  }

  protected async loadEarlier() {
    this.heightBefore = this.lines()?.nativeElement.scrollHeight ?? 0 ;
    const before = this.store.entries() ;
    await this.store.loadEarlier() ;
    if( this.store.entries() === before ) {
      this.heightBefore = 0 ;
    }
  }

  protected toggleFollowing() {
    this.isAtEnd = true ;
    this.store.following.update( f => !f ) ;
  }

  protected search( event:Event ) {
    event.preventDefault() ;
    if( this.text().trim() ) {
      this.store.search( this.text() ) ;
    }
  }

  protected backToFile() {
    this.text.set( '' ) ;
    this.isAtEnd = true ;
    this.store.reload() ;
  }

  protected clean() {
    this.cleaning.set( false ) ;
    this.store.clean() ;
  }

  protected valueOf( event:Event ):string {
    return ( event.target as HTMLInputElement | HTMLSelectElement ).value ;
  }

  protected sizeOf( bytes:number ):string {
    return bytes < 1024 * 1024 ? `${Math.ceil( bytes / 1024 )} KB` : `${( bytes / 1024 / 1024 ).toFixed( 1 )} MB` ;
  }
}
