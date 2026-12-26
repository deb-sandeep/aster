import { Component, inject, OnInit } from '@angular/core' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { Schedule } from '../../../shared/entities/meds' ;
import { SettingsStore } from '../state/settings.store' ;

interface Field {
  id:keyof Schedule ;
  label:string ;
  hint:string ;
  min:number ;
  max:number ;
}

@Component( {
  selector: 'settings-page',
  imports: [ AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent ],
  templateUrl: './settings-page.component.html',
  styleUrl: './settings-page.component.css'
} )
export class SettingsPageComponent implements OnInit {

  protected store = inject( SettingsStore ) ;

  protected readonly fields:Field[] = [
    {
      id: 'orderDay',
      label: 'Order day',
      hint: 'Day of the month, up to 28',
      min: 1,
      max: 28,
    },
    {
      id: 'deliveryDays',
      label: 'Days for delivery',
      hint: 'From the order until the medicines are there',
      min: 0,
      max: 30,
    },
    {
      id: 'marginDays',
      label: 'Margin in days',
      hint: 'Medicines aim to last this much longer than the delivery. Large packs can end sooner',
      min: 0,
      max: 60,
    },
    {
      id: 'noticeDays',
      label: 'Notice in days',
      hint: 'A mail comes this long before the order day',
      min: 1,
      max: 21,
    },
  ] ;

  ngOnInit() {
    this.store.load() ;
  }

  protected setValue( id:keyof Schedule, event:Event ) {
    this.store.change( { [ id ]: +( event.target as HTMLInputElement ).value } ) ;
  }
}
