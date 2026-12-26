import { Alert, bootstrapAsterApp } from '@aster/client-core' ;
import { AppPageComponent } from './features/apps/pages/app-page.component' ;
import { AppsPageComponent } from './features/apps/pages/apps-page.component' ;
import { AppsStore } from './features/apps/state/apps.store' ;
import { HistoryPageComponent } from './features/history/pages/history-page.component' ;
import { HistoryStore } from './features/history/state/history.store' ;
import { LaunchpadAdminPageComponent } from './features/launchpad/pages/launchpad-admin-page.component' ;
import { LaunchpadAdminStore } from './features/launchpad/state/launchpad-admin.store' ;
import { MailKeysPageComponent } from './features/mail/pages/mail-keys-page.component' ;
import { MailPageComponent } from './features/mail/pages/mail-page.component' ;
import { MailSettingsPageComponent } from './features/mail/pages/mail-settings-page.component' ;
import { MailsPageComponent } from './features/mail/pages/mails-page.component' ;
import { MailKeysStore } from './features/mail/state/mail-keys.store' ;
import { MailSettingsStore } from './features/mail/state/mail-settings.store' ;
import { MailStore } from './features/mail/state/mail.store' ;
import { MailsStore } from './features/mail/state/mails.store' ;
import { UserPageComponent } from './features/users/pages/user-page.component' ;
import { UserStore } from './features/users/state/user.store' ;
import { UsersPageComponent } from './features/users/pages/users-page.component' ;
import { UsersStore } from './features/users/state/users.store' ;

bootstrapAsterApp( {
  appId: 'gateway',
  title: 'Admin',
  menu: [
    { routePath: 'apps', iconName: 'hdd-stack', label: 'Apps' },
    { routePath: 'launchpad', iconName: 'grid', label: 'Launchpad' },
    { routePath: 'users', iconName: 'people', label: 'Users' },
    { routePath: 'mail', iconName: 'envelope', label: 'Mail' },
    { routePath: 'history', iconName: 'clock-history', label: 'History' },
    { routePath: 'docs', iconName: 'book', label: 'Docs' },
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
      path: 'mail',
      title: 'Mail',
      component: MailsPageComponent,
      providers: [ MailsStore, Alert.AlertService ],
    },
    {
      path: 'mail/settings',
      title: 'Mail settings',
      component: MailSettingsPageComponent,
      providers: [ MailSettingsStore, Alert.AlertService ],
    },
    {
      path: 'mail/keys',
      title: 'Mail keys',
      component: MailKeysPageComponent,
      providers: [ MailKeysStore, Alert.AlertService ],
    },
    {
      path: 'mail/:id',
      title: 'Mail',
      component: MailPageComponent,
      providers: [ MailStore, Alert.AlertService ],
    },
    {
      path: 'history',
      title: 'History',
      component: HistoryPageComponent,
      providers: [ HistoryStore, Alert.AlertService ],
    },
    {
      path: 'docs',
      // Loaded when it is opened: the other pages don't need the text
      loadChildren: () => import( './features/docs/docs.routes' ).then( m => m.DOCS_ROUTES ),
    },
    { path: '**', redirectTo: 'apps' },
  ],
} ).catch( err => console.error( err ) ) ;
