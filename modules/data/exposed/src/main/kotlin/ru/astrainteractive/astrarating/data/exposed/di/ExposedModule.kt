package ru.astrainteractive.astrarating.data.exposed.di

import com.charleskorn.kaml.YamlException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.StringFormat
import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.core.Slf4jSqlDebugLogger
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import ru.astrainteractive.astralibs.coroutines.withTimings
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.util.parse
import ru.astrainteractive.astralibs.util.parseOrWriteIntoDefault
import ru.astrainteractive.astrarating.data.exposed.model.DbRatingConfiguration
import ru.astrainteractive.astrarating.data.exposed.table.UserRatingTable
import ru.astrainteractive.astrarating.data.exposed.table.UserTable
import ru.astrainteractive.klibs.kstorage.api.asStateFlowMutableKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.klibs.kstorage.api.value.ValueFactory
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.klibs.mikro.core.util.tryCast
import ru.astrainteractive.klibs.mikro.exposed.util.connectAsFlow
import java.io.File
import java.sql.Connection
import kotlin.time.Duration.Companion.seconds

class ExposedModule(
    stringFormat: StringFormat,
    dataFolder: File,
    defaultConfig: ValueFactory<DbRatingConfiguration>
) : Logger by JUtiltLogger("AstraRating-ExposedModule") {
    private val coroutineScope = CoroutineFeature.IO.withTimings()

    private val configFile = dataFolder.resolve("database.yml")

    private val dbConfigurationConfig = DefaultMutableKrate(
        factory = defaultConfig,
        loader = {
            stringFormat.parseOrWriteIntoDefault(
                file = configFile,
                default = defaultConfig::create,
                logger = this
            )
        }
    ).asStateFlowMutableKrate()

    val databaseMutex = Mutex()

    val databaseFlow: Flow<Database> = dbConfigurationConfig
        .cachedStateFlow
        .map { dbConfig -> dbConfig.databaseConfiguration }
        .connectAsFlow(mutex = databaseMutex, databaseConfig = DatabaseConfig { defaultMaxAttempts = 1 })
        .onEach { database ->
            TransactionManager.managerFor(database).defaultIsolationLevel = Connection.TRANSACTION_SERIALIZABLE
            transaction(database) {
                addLogger(Slf4jSqlDebugLogger)
                SchemaUtils.create(UserTable, UserRatingTable)
            }
        }
        .retryWhen { t, _ ->
            error(t) { "#databaseFlow could not open the database, next attempt in 5 seconds" }
            delay(5.seconds)
            true
        }
        .shareIn(
            scope = coroutineScope,
            started = SharingStarted.Eagerly,
            replay = 1
        )

    @Suppress("TrivialLambdaReference")
    val lifecycle: Lifecycle by lazy {
        Lifecycle.Lambda(
            onReload = {
                stringFormat.parse<DbRatingConfiguration>(configFile)
                    .onSuccess { dbConfig -> dbConfigurationConfig.save(dbConfig) }
                    .onFailure { t ->
                        val place = t.tryCast<YamlException>()?.run { " at line $line, column $column" }.orEmpty()
                        error { "Could not read ${configFile.name}, settings are kept: ${t::class.simpleName}$place" }
                    }
            },
            onDisable = {
                coroutineScope.cancel()
            }
        )
    }
}
