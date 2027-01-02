/** See aster-dictation.js, which other applications copy. Import it for its effect: it defines the class. */
export {} ;

declare global {
  class AsterDictation {
    constructor( options:{
      url:string ;
      getTicket:() => Promise<string> ;
      onText:( settled:string, newest:string ) => void ;
      onDone:( text:string, job:number | null ) => void ;
      onFailed:( reason:string ) => void ;
      onLevel?:( level:number ) => void ;
    } ) ;
    start():void ;
    stop():void ;
    cancel():void ;
  }
}
