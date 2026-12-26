import { inject } from '@angular/core' ;
import { Router } from '@angular/router' ;
import { Alert, bootstrapAsterApp, jobsRoute } from '@aster/client-core' ;
import { CountPageComponent } from './features/count/pages/count-page.component' ;
import { CountStore } from './features/count/state/count.store' ;
import { ChemicalPageComponent } from './features/medicines/pages/chemical-page.component' ;
import { MedicinePageComponent } from './features/medicines/pages/medicine-page.component' ;
import { MedicinesPageComponent } from './features/medicines/pages/medicines-page.component' ;
import { ChemicalStore } from './features/medicines/state/chemical.store' ;
import { MedicineStore } from './features/medicines/state/medicine.store' ;
import { MedicinesStore } from './features/medicines/state/medicines.store' ;
import { NeedPageComponent } from './features/need/pages/need-page.component' ;
import { NeedStore } from './features/need/state/need.store' ;
import { OrdersPageComponent } from './features/order/pages/orders-page.component' ;
import { PlanPageComponent } from './features/order/pages/plan-page.component' ;
import { OrdersStore } from './features/order/state/orders.store' ;
import { PlanStore } from './features/order/state/plan.store' ;
import { OverviewPageComponent } from './features/overview/pages/overview-page.component' ;
import { OverviewStore } from './features/overview/state/overview.store' ;
import { PeoplePageComponent } from './features/people/pages/people-page.component' ;
import { PersonPageComponent } from './features/people/pages/person-page.component' ;
import { PeopleStore } from './features/people/state/people.store' ;
import { PersonStore } from './features/people/state/person.store' ;
import { SettingsPageComponent } from './features/settings/pages/settings-page.component' ;
import { SettingsStore } from './features/settings/state/settings.store' ;

bootstrapAsterApp( {
  appId: 'meds-tracker',
  title: 'Meds Tracker',
  menu: [
    { routePath: '/overview', iconName: 'speedometer2', label: 'Overview' },
    { routePath: '/order', iconName: 'cart', label: 'Order' },
    { routePath: '/count', iconName: 'clipboard-check', label: 'Count' },
    { routePath: '/need', iconName: 'currency-rupee', label: 'Monthly need' },
    { routePath: '/medicines', iconName: 'capsule', label: 'Medicines' },
    { routePath: '/people', iconName: 'people', label: 'People' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs' },
    { routePath: '/settings', iconName: 'sliders', label: 'Settings' },
  ],
  routes: [
    { path: '', pathMatch: 'full', redirectTo: 'overview' },
    {
      path: 'overview',
      title: 'Overview',
      component: OverviewPageComponent,
      providers: [ OverviewStore, Alert.AlertService ],
    },
    {
      path: 'order',
      title: 'Order',
      component: PlanPageComponent,
      data: { kind: 'MONTHLY' },
      providers: [ PlanStore, Alert.AlertService ],
    },
    {
      path: 'order/early',
      title: 'Buy early',
      component: PlanPageComponent,
      data: { kind: 'EARLY' },
      providers: [ PlanStore, Alert.AlertService ],
    },
    {
      path: 'orders',
      title: 'Earlier orders',
      component: OrdersPageComponent,
      providers: [ OrdersStore, Alert.AlertService ],
    },
    {
      // Mails link to it
      path: 'order/:id',
      redirectTo: ( { params } ) => inject( Router ).createUrlTree(
        [ '/orders' ], { queryParams: { order: params[ 'id' ] } } ),
    },
    {
      path: 'count',
      title: 'Count',
      component: CountPageComponent,
      providers: [ CountStore, Alert.AlertService ],
    },
    {
      path: 'need',
      title: 'Monthly need',
      component: NeedPageComponent,
      providers: [ NeedStore, Alert.AlertService ],
    },
    {
      path: 'medicines',
      title: 'Medicines',
      component: MedicinesPageComponent,
      providers: [ MedicinesStore, Alert.AlertService ],
    },
    {
      path: 'medicines/:id',
      title: 'Medicine',
      component: MedicinePageComponent,
      providers: [ MedicineStore, Alert.AlertService ],
    },
    {
      path: 'chemicals/:id',
      title: 'Chemical',
      component: ChemicalPageComponent,
      providers: [ ChemicalStore, Alert.AlertService ],
    },
    {
      path: 'people',
      title: 'People',
      component: PeoplePageComponent,
      providers: [ PeopleStore, Alert.AlertService ],
    },
    {
      path: 'people/:id',
      title: 'Person',
      component: PersonPageComponent,
      providers: [ PersonStore, Alert.AlertService ],
    },
    {
      path: 'settings',
      title: 'Settings',
      component: SettingsPageComponent,
      providers: [ SettingsStore, Alert.AlertService ],
    },
    jobsRoute( 'jobs', 'manager' ),
  ],
} ).catch( err => console.error( err ) ) ;
