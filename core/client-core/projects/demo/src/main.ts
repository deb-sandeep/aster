import { Alert, bootstrapAsterApp, jobsRoute } from '@aster/client-core' ;
import { ComponentsPage } from './components-page' ;

/** Tries out client core in the browser. Never released. */
bootstrapAsterApp( {
  appId: 'demo',
  title: 'Demo > Client core',
  menu: [
    { routePath: '/components', iconName: 'grid', label: 'Components' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs' },
    { routePath: '/admin', iconName: 'gear', label: 'Not for this user', role: 'admin' },
  ],
  routes: [
    { path: '', pathMatch: 'full', redirectTo: 'components' },
    {
      path: 'components',
      title: 'Components',
      component: ComponentsPage,
      providers: [ Alert.AlertService ],
    },
    jobsRoute(),
  ],
} ).catch( err => console.error( err ) ) ;
