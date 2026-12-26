import { Alert, bootstrapAsterApp } from '@aster/client-core' ;
import { AccountPageComponent } from './features/account/pages/account-page.component' ;
import { AccountStore } from './features/account/state/account.store' ;
import { AlertsPageComponent } from './features/alerts/pages/alerts-page.component' ;
import { AlertsStore } from './features/alerts/state/alerts.store' ;
import { LaunchpadPageComponent } from './features/launchpad/pages/launchpad-page.component' ;
import { LaunchpadStore } from './features/launchpad/state/launchpad.store' ;
import { LoginPageComponent } from './features/login/pages/login-page.component' ;
import { LoginStore } from './features/login/state/login.store' ;

bootstrapAsterApp( {
  appId: 'gateway',
  title: 'Home',
  routes: [
    {
      path: '',
      pathMatch: 'full',
      component: LaunchpadPageComponent,
      providers: [ LaunchpadStore ],
    },
    {
      path: 'login',
      title: 'Log in',
      component: LoginPageComponent,
      providers: [ LoginStore ],
    },
    {
      path: 'account',
      title: 'Your account',
      component: AccountPageComponent,
      providers: [ AccountStore, Alert.AlertService ],
    },
    {
      path: 'alerts',
      title: 'Alerts',
      component: AlertsPageComponent,
      providers: [ AlertsStore, Alert.AlertService ],
    },
    { path: '**', redirectTo: '' },
  ],
} ).catch( err => console.error( err ) ) ;
