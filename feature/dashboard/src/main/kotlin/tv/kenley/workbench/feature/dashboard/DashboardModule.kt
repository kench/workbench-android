package tv.kenley.workbench.feature.dashboard

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import tv.kenley.workbench.core.card.CardType

/** The dashboard's own card types. */
@Module
@InstallIn(SingletonComponent::class)
internal interface DashboardModule {
  @Binds @IntoSet fun devicesOverview(card: DevicesOverviewCard): CardType<*>

  @Binds @IntoSet fun deviceStatus(card: DeviceStatusCard): CardType<*>

  @Binds @IntoSet fun deviceLocation(card: DeviceLocationCard): CardType<*>

  @Binds @IntoSet fun deviceUplinks(card: DeviceUplinksCard): CardType<*>

  @Binds @IntoSet fun deviceStreams(card: DeviceStreamsCard): CardType<*>
}
