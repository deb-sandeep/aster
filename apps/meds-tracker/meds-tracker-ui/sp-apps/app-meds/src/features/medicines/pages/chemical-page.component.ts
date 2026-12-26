import { Component, inject, OnInit } from '@angular/core' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ColumnHeadComponent } from '../../../shared/components/column-head.component' ;
import { strengthText } from '../../../shared/entities/strength' ;
import { ChemicalStore, leftText } from '../state/chemical.store' ;

@Component( {
  selector: 'chemical-page',
  imports: [ AlertsDisplayComponent, ColumnHeadComponent, PageTitleComponent, PageToolbarComponent,
             RouterLink, ToolbarActionComponent ],
  templateUrl: './chemical-page.component.html',
  styleUrl: './medicines.css'
} )
export class ChemicalPageComponent implements OnInit {

  protected store = inject( ChemicalStore ) ;
  private router = inject( Router ) ;
  private id = Number( inject( ActivatedRoute ).snapshot.paramMap.get( 'id' ) ) ;

  protected readonly leftText = leftText ;
  protected readonly strengthText = strengthText ;

  ngOnInit() {
    this.store.load( this.id ) ;
  }

  protected back() {
    this.router.navigate( [ '/medicines' ] ) ;
  }
}
