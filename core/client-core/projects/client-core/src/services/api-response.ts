/** The envelope of every response, successful or not. */
export interface APIResponse<T = unknown> {
  data:T ;
  executionResult:{
    status:'OK' | 'ERROR' ;
    message:string ;
    errorId:string | null ;
  } ;
}
