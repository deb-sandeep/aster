import { Alert, bootstrapAsterApp, jobsRoute } from '@aster/client-core' ;
import { DatabasesPageComponent } from './features/databases/pages/databases-page.component' ;
import { DatabasesStore } from './features/databases/state/databases.store' ;
import { OverviewPageComponent } from './features/overview/pages/overview-page.component' ;
import { OverviewStore } from './features/overview/state/overview.store' ;
import { screenshotRoutes } from './features/screenshots/screenshot.routes' ;

bootstrapAsterApp( {
  appId: 'home-backup',
  title: 'Home Backup',
  menu: [
    { routePath: '/overview', iconName: 'shield-check', label: 'Overview' },
    { routePath: '/databases', iconName: 'database', label: 'Databases' },
    { routePath: '/screenshots', iconName: 'images', label: 'Screenshots' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs' },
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
      path: 'databases',
      title: 'Databases',
      component: DatabasesPageComponent,
      providers: [ DatabasesStore, Alert.AlertService ],
    },
    screenshotRoutes( 'screenshots' ),
    jobsRoute( 'jobs', 'operator' ),
  ],
} ).catch( err => console.error( err ) ) ;
