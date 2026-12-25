import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export interface Note {
  id:number ;
  text:string ;
  author:string ;
  done:boolean ;
  createdAt:string ;
  doneAt:string | null ;
}

@Injectable( {
  providedIn: 'root'
} )
export class NoteApiService extends RemoteService {

  getNotes():Promise<Note[]> {
    return this.getPromise( '/Board/Note' ) ;
  }

  addNote( text:string ):Promise<Note> {
    return this.postPromise( '/Board/Note', { text } ) ;
  }

  markDone( id:number ):Promise<Note> {
    return this.putPromise( `/Board/Note/${id}/Done` ) ;
  }
}
