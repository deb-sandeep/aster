import { computed, Injectable, signal } from '@angular/core' ;
import { choiceColumn, numberColumn, TableView, textColumn } from '@aster/client-core' ;
import { stockText } from '../../../shared/entities/form' ;
import { Chemical, ChemicalUse } from '../../../shared/entities/meds' ;
import { strengthText } from '../../../shared/entities/strength' ;
import { BaseStore } from '../../../shared/state/base.store' ;

export function leftText( use:ChemicalUse ):string {
  return use.medicine.counted ? stockText( use.medicine.left, use.medicine ) : 'Not counted' ;
}

@Injectable()
export class ChemicalStore extends BaseStore {

  readonly chemical = signal<Chemical | null>( null ) ;

  private uses = computed( () => this.chemical()?.uses ?? [] ) ;

  readonly usesTable = new TableView<ChemicalUse>( () => this.uses(), {
    name: textColumn( u => u.medicine.name ),
    // As text, since the units differ
    strength: textColumn( u => strengthText( u, u.medicine.form ) ),
    left: numberColumn(
      u => u.medicine.counted ? u.medicine.left / u.medicine.packSize : null, 'packs' ),
    inUse: choiceColumn( u => u.medicine.inUse ? 'Yes' : 'No' ),
  } ) ;

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => this.chemical.set( await this.api.getChemical( id ) ) ) ;
  }
}
