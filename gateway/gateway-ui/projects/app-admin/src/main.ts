import { Alert, bootstrapAsterApp } from '@aster/client-core' ;
import { UserPageComponent } from './features/user/user-page.component' ;
import { UserStore } from './features/user/user.store' ;
import { UsersPageComponent } from './features/user/users-page.component' ;
import { UsersStore } from './features/user/users.store' ;

bootstrapAsterApp( {
  appId: 'gateway',
  title: 'Admin',
  menu: [
    { routePath: 'users', iconName: 'people', label: 'Users' },
  ],
  routes: [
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
    { path: '**', redirectTo: 'users' },
  ],
} ).catch( err => console.error( err ) ) ;
