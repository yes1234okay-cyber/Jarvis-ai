package app.jarvis
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Msg(val mine: Boolean, val text: String, @PrimaryKey(autoGenerate = true) val id: Long = 0)
@Dao interface MsgDao {
  @Query("SELECT * FROM Msg ORDER BY id") fun all(): Flow<List<Msg>>
  @Query("SELECT * FROM Msg ORDER BY id DESC LIMIT 12") suspend fun recent(): List<Msg>
  @Insert suspend fun add(m: Msg)
  @Query("DELETE FROM Msg") suspend fun clear()
}
@Database(entities = [Msg::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() { abstract fun msgs(): MsgDao }
val Context.prefs by preferencesDataStore("settings")
