import { Routes } from '@angular/router' ;
import { HelpPageComponent } from './pages/help-page.component' ;
import { HelpStore } from './state/help.store' ;
import { FIRST_TOPIC, topicOf } from './state/library' ;

export const HELP_ROUTES:Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: FIRST_TOPIC.id,
  },
  {
    path: ':topic',
    title: route => topicOf( route.params[ 'topic' ] )?.title ?? 'Help',
    component: HelpPageComponent,
    providers: [ HelpStore ],
  },
] ;
