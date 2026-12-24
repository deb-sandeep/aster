import { bootstrapAsterApp } from '@aster/client-core' ;
import { LaunchpadPageComponent } from './features/launchpad/launchpad-page.component' ;
import { LaunchpadStore } from './features/launchpad/launchpad.store' ;

bootstrapAsterApp( {
  appId: 'gateway',
  title: 'Home',
  routes: [
    {
      path: '',
      component: LaunchpadPageComponent,
      providers: [ LaunchpadStore ],
    },
    { path: '**', redirectTo: '' },
  ],
} ).catch( err => console.error( err ) ) ;
