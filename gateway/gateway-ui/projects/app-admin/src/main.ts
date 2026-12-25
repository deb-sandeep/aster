import { Alert, bootstrapAsterApp } from '@aster/client-core' ;
import { AppPageComponent } from './features/app/app-page.component' ;
import { AppsPageComponent } from './features/app/apps-page.component' ;
import { AppsStore } from './features/app/apps.store' ;
import { HistoryPageComponent } from './features/history/history-page.component' ;
import { HistoryStore } from './features/history/history.store' ;
import { LaunchpadAdminPageComponent } from './features/launchpad/launchpad-admin-page.component' ;
import { LaunchpadAdminStore } from './features/launchpad/launchpad-admin.store' ;
import { UserPageComponent } from './features/user/user-page.component' ;
import { UserStore } from './features/user/user.store' ;
import { UsersPageComponent } from './features/user/users-page.component' ;
import { UsersStore } from './features/user/users.store' ;

bootstrapAsterApp( {
  appId: 'gateway',
  title: 'Admin',
  menu: [
    { routePath: 'apps', iconName: 'hdd-stack', label: 'Apps' },
    { routePath: 'launchpad', iconName: 'grid', label: 'Launchpad' },
    { routePath: 'users', iconName: 'people', label: 'Users' },
    { routePath: 'history', iconName: 'clock-history', label: 'History' },
  ],
  routes: [
    {
      path: 'apps',
      title: 'Applications',
      component: AppsPageComponent,
      providers: [ AppsStore, Alert.AlertService ],
    },
    {
      path: 'apps/:id',
      title: 'Application',
      component: AppPageComponent,
      providers: [ AppsStore, Alert.AlertService ],
    },
    {
      path: 'launchpad',
      title: 'Launchpad',
      component: LaunchpadAdminPageComponent,
      providers: [ LaunchpadAdminStore, Alert.AlertService ],
    },
    {
      path: 'users',
      title: 'Users',
      component: UsersPageComponent,
      providers: [ UsersStore, Alert.AlertService ],
    },
    {
      path: 'users/:id',
      title: 'User',
      component: UserPageComponent,
      providers: [ UserStore, Alert.AlertService ],
    },
    {
      path: 'history',
      title: 'History',
      component: HistoryPageComponent,
      providers: [ HistoryStore, Alert.AlertService ],
    },
    { path: '**', redirectTo: 'apps' },
  ],
} ).catch( err => console.error( err ) ) ;
