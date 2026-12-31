package ru.astrainteractive.astrarating.data.exposed.rating

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.sum
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig
import ru.astrainteractive.astrarating.data.dao.rating.api.RatingRepository
import ru.astrainteractive.astrarating.data.dao.rating.model.NewUser
import ru.astrainteractive.astrarating.data.dao.rating.model.RatedUser
import ru.astrainteractive.astrarating.data.dao.rating.model.RatingStorageError
import ru.astrainteractive.astrarating.data.dao.rating.model.RatingType
import ru.astrainteractive.astrarating.data.dao.rating.model.User
import ru.astrainteractive.astrarating.data.dao.rating.model.UserRating
import ru.astrainteractive.astrarating.data.exposed.table.UserRatingTable
import ru.astrainteractive.astrarating.data.exposed.table.UserTable
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.kstorage.api.getValue
import ru.astrainteractive.klibs.mikro.core.coroutines.propagateCancellationException
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import java.util.UUID
import kotlin.Result.Companion.success
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@Suppress("TooManyFunctions")
internal class ExposedRatingRepository(
    private val databaseFlow: Flow<Database>,
    private val databaseMutex: Mutex,
    private val clock: Clock,
    configKrate: CachedKrate<AstraRatingConfig>
) : RatingRepository, Logger by JUtiltLogger("AstraRating-RatingDBApi") {
    private val config by configKrate

    private fun <T> Result<T>.logFailure(): Result<T> {
        if (!config.debug) return this
        onFailure { t -> error(t) { t.message ?: t.localizedMessage } }
        return this
    }

    private suspend fun <T> query(statement: JdbcTransaction.() -> T): Result<T> {
        withTimeoutOrNull(MAX_TIMEOUT) { databaseFlow.first() }
            ?: return Result.failure<T>(RatingStorageError.DatabaseUnavailable()).logFailure()
        return runCatching {
            databaseMutex.withLock {
                transaction(databaseFlow.first()) {
                    maxAttempts = 1
                    statement.invoke(this)
                }
            }
        }
            .propagateCancellationException()
            .fold(onSuccess = ::success, onFailure = { t -> Result.failure<T>(RatingStorageError.QueryFailed(t)) })
            .logFailure()
    }

    private fun userOf(row: ResultRow): User {
        return User(
            id = row[UserTable.id].value,
            minecraftUUID = row[UserTable.minecraftUUID],
            minecraftName = row[UserTable.minecraftName],
            lastUpdated = Instant.fromEpochMilliseconds(row[UserTable.lastUpdated])
        )
    }

    private fun insertUserRow(minecraftUUID: String, minecraftName: String, lastUpdated: Instant): Long {
        return UserTable.insertAndGetId { statement ->
            statement[UserTable.lastUpdated] = lastUpdated.toEpochMilliseconds()
            statement[UserTable.minecraftUUID] = minecraftUUID
            statement[UserTable.minecraftName] = minecraftName
        }.value
    }

    private fun resolveUserId(user: User): Long {
        return UserTable.select(UserTable.id)
            .where { UserTable.minecraftUUID.eq(user.minecraftUUID) }
            .firstOrNull()
            ?.get(UserTable.id)
            ?.value
            ?: insertUserRow(
                minecraftUUID = user.minecraftUUID,
                minecraftName = user.minecraftName,
                lastUpdated = user.lastUpdated
            )
    }

    override suspend fun fetchUser(playerUUID: UUID): Result<User?> {
        return query {
            UserTable.selectAll()
                .where { UserTable.minecraftUUID.eq(playerUUID.toString()) }
                .limit(1)
                .map(::userOf)
                .firstOrNull()
        }
    }

    override suspend fun updateUser(user: User): Result<Unit> {
        return query {
            UserTable.update(
                where = { UserTable.minecraftUUID.eq(user.minecraftUUID) },
                body = { statement ->
                    statement[UserTable.minecraftName] = user.minecraftName
                    statement[UserTable.lastUpdated] = user.lastUpdated.toEpochMilliseconds()
                }
            )
        }.map { _ -> }
    }

    override suspend fun insertUser(user: NewUser): Result<User> {
        val lastUpdated = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds())
        return query {
            insertUserRow(
                minecraftUUID = user.minecraftUUID.toString(),
                minecraftName = user.minecraftName,
                lastUpdated = lastUpdated
            )
        }.map { id ->
            User(
                id = id,
                minecraftUUID = user.minecraftUUID.toString(),
                minecraftName = user.minecraftName,
                lastUpdated = lastUpdated
            )
        }
    }

    override suspend fun insertUserRating(
        reporter: User?,
        reported: User,
        message: String,
        type: RatingType,
        ratingValue: Int
    ): Result<Long> {
        return query {
            val reporterId = reporter?.let(::resolveUserId)
            val reportedId = resolveUserId(reported)
            UserRatingTable.insertAndGetId { statement ->
                statement[UserRatingTable.userCreatedReport] = reporterId
                statement[UserRatingTable.reportedUser] = reportedId
                statement[UserRatingTable.rating] = ratingValue
                statement[UserRatingTable.message] = message
                statement[UserRatingTable.time] = clock.now().toEpochMilliseconds()
                statement[UserRatingTable.ratingTypeIndex] = type.ordinal
            }.value
        }
    }

    override suspend fun deleteUserRating(rating: UserRating): Result<Unit> {
        return query {
            UserRatingTable.deleteWhere {
                UserRatingTable.id.eq(rating.id).and { UserRatingTable.time.eq(rating.time.toEpochMilliseconds()) }
            }
        }.map { _ -> }
    }

    override suspend fun fetchUserRatings(playerUUID: UUID): Result<List<UserRating>> {
        val reportedUser = fetchUser(playerUUID)
            .getOrElse { t -> return Result.failure(t) }
            ?: return Result.success(emptyList())
        return query {
            UserRatingTable
                .join(
                    otherTable = UserTable,
                    onColumn = UserRatingTable.userCreatedReport,
                    otherColumn = UserTable.id,
                    joinType = JoinType.LEFT,
                )
                .selectAll()
                .where { UserRatingTable.reportedUser.eq(reportedUser.id) }
                .map { row ->
                    UserRating(
                        id = row[UserRatingTable.id].value,
                        reportedUser = reportedUser,
                        userCreatedReport = row[UserRatingTable.userCreatedReport]?.let { reporterId ->
                            User(
                                id = reporterId.value,
                                minecraftName = row[UserTable.minecraftName],
                                minecraftUUID = row[UserTable.minecraftUUID],
                                lastUpdated = Instant.fromEpochMilliseconds(row[UserTable.lastUpdated])
                            )
                        },
                        time = Instant.fromEpochMilliseconds(row[UserRatingTable.time]),
                        rating = row[UserRatingTable.rating],
                        ratingType = RatingType.entries
                            .getOrNull(row[UserRatingTable.ratingTypeIndex])
                            ?: RatingType.USER_RATING,
                        message = row[UserRatingTable.message]
                    )
                }
        }
    }

    override suspend fun fetchUserTotalRating(playerUUID: UUID): Result<Int> {
        return query {
            val ratingsSum = UserRatingTable.rating.sum()

            UserRatingTable
                .join(
                    otherTable = UserTable,
                    onColumn = UserRatingTable.reportedUser,
                    otherColumn = UserTable.id,
                    joinType = JoinType.INNER,
                )
                .select(ratingsSum)
                .where { UserTable.minecraftUUID.eq(playerUUID.toString()) }
                .firstOrNull()
                ?.get(ratingsSum)
                ?: 0
        }
    }

    override suspend fun fetchUsersTotalRating(): Result<List<RatedUser>> {
        return query {
            val ratingsSum = UserRatingTable.rating.sum().alias("rating_total")
            val ratingsCount = UserRatingTable.rating.count().alias("rating_count")
            val lastUpdated = UserRatingTable.time.max().alias("last_updated")

            UserTable
                .join(
                    otherTable = UserRatingTable,
                    onColumn = UserTable.id,
                    otherColumn = UserRatingTable.reportedUser,
                    joinType = JoinType.INNER,
                )
                .select(
                    UserTable.id,
                    UserTable.minecraftUUID,
                    UserTable.minecraftName,
                    ratingsSum,
                    ratingsCount,
                    lastUpdated
                )
                .groupBy(UserTable.id)
                .map { row ->
                    RatedUser(
                        user = User(
                            id = row[UserTable.id].value,
                            minecraftUUID = row[UserTable.minecraftUUID],
                            minecraftName = row[UserTable.minecraftName],
                            lastUpdated = Instant.fromEpochMilliseconds(row[lastUpdated] ?: 0L),
                        ),
                        ratingTotal = row[ratingsSum] ?: 0,
                        ratingCounts = row[ratingsCount]
                    )
                }
        }
    }

    override suspend fun countPlayerTotalDayRated(playerUUID: UUID): Result<Long> {
        val user = fetchUser(playerUUID).getOrElse { t -> return Result.failure(t) } ?: return Result.success(0L)
        return query {
            UserRatingTable.selectAll()
                .where {
                    UserRatingTable.userCreatedReport.eq(user.id).and {
                        UserRatingTable.time.greater(clock.now().minus(1.days).toEpochMilliseconds())
                    }
                }
                .count()
        }
    }

    override suspend fun countPlayerOnPlayerDayRated(playerUUID: UUID, ratedPlayerUUID: UUID): Result<Long> {
        val playerCreatedReport = fetchUser(playerUUID)
            .getOrElse { t -> return Result.failure(t) }
            ?: return Result.success(0L)
        val ratedPlayer = fetchUser(ratedPlayerUUID)
            .getOrElse { t -> return Result.failure(t) }
            ?: return Result.success(0L)
        return query {
            UserRatingTable.selectAll()
                .where {
                    UserRatingTable.userCreatedReport
                        .eq(playerCreatedReport.id)
                        .and { UserRatingTable.reportedUser.eq(ratedPlayer.id) }
                }
                .count()
        }
    }

    companion object {
        private val MAX_TIMEOUT = 5.seconds
    }
}
