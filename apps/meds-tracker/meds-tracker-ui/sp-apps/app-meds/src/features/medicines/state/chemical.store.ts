import { computed, Injectable, signal } from '@angular/core' ;
import { stockText } from '../../../shared/entities/form' ;
import { Chemical, ChemicalUse } from '../../../shared/entities/meds' ;
import { strengthText } from '../../../shared/entities/strength' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

export function leftText( use:ChemicalUse ):string {
  return use.medicine.counted ? stockText( use.medicine.left, use.medicine ) : 'Not counted' ;
}

@Injectable()
export class ChemicalStore extends BaseStore {

  readonly chemical = signal<Chemical | null>( null ) ;

  private uses = computed( () => this.chemical()?.uses ?? [] ) ;

  readonly usesTable = new TableView<ChemicalUse>( () => this.uses(), u => u.medicine.id, {
    name: { value: u => u.medicine.name },
    // As text, since the units differ
    strength: { value: u => strengthText( u, u.medicine.form ) || null },
    left: {
      // In packs, as in the other tables
      value: u => u.medicine.counted ? u.medicine.left / u.medicine.packSize : null,
      text: u => leftText( u ),
    },
    inUse: { value: u => u.medicine.inUse ? 'Yes' : 'No' },
  } ) ;

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => this.chemical.set( await this.api.getChemical( id ) ) ) ;
  }
}
