import { inject } from '@angular/core' ;
import { Alert, bootstrapAsterApp, jobsRoute, SessionService } from '@aster/client-core' ;
import { DatabasesPageComponent } from './features/databases/pages/databases-page.component' ;
import { DatabasesStore } from './features/databases/state/databases.store' ;
import { OverviewPageComponent } from './features/overview/pages/overview-page.component' ;
import { OverviewStore } from './features/overview/state/overview.store' ;
import { screenshotRoutes } from './features/screenshots/screenshot.routes' ;

bootstrapAsterApp( {
  appId: 'home-backup',
  title: 'Home Backup',
  menu: [
    { routePath: '/overview', iconName: 'shield-check', label: 'Overview', role: 'operator' },
    { routePath: '/databases', iconName: 'database', label: 'Databases', role: 'operator' },
    { routePath: '/screenshots', iconName: 'images', label: 'Screenshots', role: 'historian' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs', role: 'operator' },
  ],
  routes: [
    {
      path: '',
      pathMatch: 'full',
      // To the first page that the user may see
      redirectTo: () => inject( SessionService ).hasRole( 'operator' ) ? 'overview' : 'screenshots',
    },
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
