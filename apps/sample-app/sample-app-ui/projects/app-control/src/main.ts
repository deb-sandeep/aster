import { Alert, bootstrapAsterApp, jobsRoute } from '@aster/client-core' ;
import { SettingsPageComponent } from './features/settings/settings-page.component' ;
import { SettingsStore } from './features/settings/settings.store' ;

bootstrapAsterApp( {
  appId: 'sample-app',
  title: 'Sample > Control',
  menu: [
    { routePath: '/settings', iconName: 'sliders', label: 'Settings' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs' },
  ],
  routes: [
    { path: '', pathMatch: 'full', redirectTo: 'settings' },
    {
      path: 'settings',
      title: 'Settings',
      component: SettingsPageComponent,
      providers: [ SettingsStore, Alert.AlertService ],
    },
    jobsRoute( 'jobs', 'operator' ),
  ],
} ).catch( err => console.error( err ) ) ;
