package id.danar.saku

import android.content.Context
import androidx.room.*
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

const val DEVICE="device"
const val LEGACY="previous"
@Entity(tableName="entries",primaryKeys=["book","id"],indices=[Index("book","day")])
data class Entry(val book:String,val id:String,val day:String,val salary:Long,
                 val amount:Long,val fixed:Long,val category:String,val note:String) {
    fun json():JSONObject = JSONObject().put("id",id).put("day",day).put("salary",salary)
        .put("amount",amount).put("fixed_cost",fixed).put("category",category).put("note",note)
        .put("removed",false)

    companion object {
        fun parse(book:String,o:JSONObject):Entry {
            fun number(key:String):Long {
                val n=o.get(key)
                require(n is Long || n is Int)
                return n.toString().toLong().also {require(it in 0..999999999999L)}
            }
            fun text(key:String)=o.get(key) as String
            val date=LocalDate.parse(text("day"))
            val e=Entry(book,text("id"),date.toString(),number("salary"),number("amount"),
                number("fixed_cost"),text("category"),text("note"))
            require(e.note.length<=160 && e.category.length<=40 && e.fixed<=e.amount)
            if(e.salary>0) require(e.id=="plan-${YearMonth.from(date)}" && date.dayOfMonth==1 && e.amount<=e.salary)
            else require(e.id.matches(Regex("tx-[a-zA-Z0-9_-]{1,45}")) && e.fixed==0L && e.amount>0)
            return e
        }
    }
}

@Entity data class MigrationFlag(@PrimaryKey val version:Int,val previous:Boolean)
@Dao interface LedgerDao {
    @Query("SELECT * FROM entries WHERE book=:book ORDER BY day DESC, rowid DESC")
    fun observe(book:String):Flow<List<Entry>>
    @Query("SELECT * FROM entries WHERE book=:book ORDER BY rowid")
    fun snapshot(book:String):List<Entry>
    @Insert(onConflict=OnConflictStrategy.REPLACE) fun put(row:Entry)
    @Insert(onConflict=OnConflictStrategy.IGNORE) fun merge(rows:List<Entry>):List<Long>
    @Query("DELETE FROM entries WHERE book=:book AND id=:id") fun remove(book:String,id:String)
    @Query("SELECT * FROM MigrationFlag WHERE version=1") fun migrated():MigrationFlag?
    @Insert fun mark(flag:MigrationFlag)
}

@Database(entities=[Entry::class,MigrationFlag::class],version=1,exportSchema=false)
abstract class Ledger:RoomDatabase() {
    abstract fun dao():LedgerDao
    companion object {
        @Volatile private var instance:Ledger?=null
        fun open(context:Context):Ledger = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext,Ledger::class.java,"saku.db")
                .build().also { instance=it }
        }
    }
    // Both books and the marker commit together. Never re-import deleted rows.
    fun migrate(context:Context) {
        val session=context.getSharedPreferences("session",0)
        if(dao().migrated()==null) {
            val uid=session.getString("uid","").orEmpty()
            runInTransaction {
                if(dao().migrated()==null) {
                    fun copy(source:String,target:String) {
                        val values=context.getSharedPreferences("ledger-$source",0).all
                        val rows=values.filterKeys { it.startsWith("row:") }.values.mapNotNull {
                            val obj=JSONObject(it.toString())
                            if(obj.optBoolean("removed")) null else Entry.parse(target,obj)
                        }
                        dao().merge(rows)
                    }
                    copy(DEVICE,DEVICE)
                    if(uid.isNotBlank() && uid!=DEVICE) copy(uid,LEGACY)
                    dao().mark(MigrationFlag(1,uid.isNotBlank() && uid!=DEVICE))
                }
            }
        }
        WorkManager.getInstance(context).cancelUniqueWork("saku")
        session.edit().clear().apply()
        context.getSharedPreferences("confirmation",0).edit().clear().apply()
    }
}
