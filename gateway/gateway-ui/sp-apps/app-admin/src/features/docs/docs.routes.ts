import { Routes } from '@angular/router' ;
import { DocsPageComponent } from './pages/docs-page.component' ;
import { DocsStore } from './state/docs.store' ;
import { FIRST_TOPIC, topicOf } from './state/library' ;

export const DOCS_ROUTES:Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: FIRST_TOPIC.id,
  },
  {
    path: ':topic',
    title: route => topicOf( route.params[ 'topic' ] )?.title ?? 'Documentation',
    component: DocsPageComponent,
    providers: [ DocsStore ],
  },
] ;
