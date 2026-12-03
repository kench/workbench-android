package tv.kenley.workbench.core.card

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

/** Declares the card type set, so the app builds and runs with no card types. */
@Module
@InstallIn(SingletonComponent::class)
interface CardModule {
  @Multibinds fun cardTypes(): Set<CardType<*>>
}
