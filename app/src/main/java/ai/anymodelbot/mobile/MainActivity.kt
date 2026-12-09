@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package ai.anymodelbot.mobile
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity:ComponentActivity() {
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); val db=AppDatabase(this); val sec=SecureStore(this); setContent { BotApp(db,sec) } }
}
private val bg=Color(0xFF0B1020); private val panel=Color(0xFF151D31); private val blue=Color(0xFF69A7FF)

@Composable private fun BotApp(db:AppDatabase,sec:SecureStore) {
    var tab by remember { mutableIntStateOf(0) }; var revision by remember { mutableIntStateOf(0) }
    var active by remember { mutableLongStateOf(db.agents().firstOrNull()?.id ?: 1L) }
    val ctx= LocalContext.current
    val providerPrefs=remember { ctx.getSharedPreferences("provider_settings",0) }
    var provider by remember { mutableStateOf(providerPrefs.getString("provider","Gemini") ?: "Gemini") }
    var base by remember { mutableStateOf(providerPrefs.getString("base_url","https://generativelanguage.googleapis.com/v1beta") ?: "https://generativelanguage.googleapis.com/v1beta") }
    var model by remember { mutableStateOf(providerPrefs.getString("model","gemini-2.5-flash-lite") ?: "gemini-2.5-flash-lite") }
    var key by remember { mutableStateOf(sec.readApiKey()) }
    MaterialTheme(colorScheme=darkColorScheme(primary=blue,background=bg,surface=panel)) {
        Scaffold(containerColor=bg,bottomBar={
            NavigationBar(containerColor=panel) {
                listOf("Chat","Agents","Skills","Memory","Settings").forEachIndexed { i,label ->
                    NavigationBarItem(selected=tab==i,onClick={tab=i},icon={
                        Icon(when(i){0->Icons.Default.Chat;1->Icons.Default.Groups;2->Icons.Default.Extension;3->Icons.Default.Bookmark;else->Icons.Default.Settings},null)
                    },label={Text(label)})
                }
            }
        }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when(tab) {
                    0->ChatPage(db,sec,active,{active=it},revision){revision++}
                    1->AgentsPage(db,active,{active=it;tab=0},revision){revision++}
                    2->SkillsPage(db,revision){revision++}
                    3->MemoryPage(db,active,revision){revision++}
                    else->SettingsPage(provider,{provider=it},base,{base=it},model,{model=it},key,{key=it;sec.saveApiKey(it)})
                }
            }
        }
    }
}

@Composable private fun ChatPage(db:AppDatabase,sec:SecureStore,agentId:Long,onAgent:(Long)->Unit,revision:Int,changed:()->Unit) {
    val ctx=LocalContext.current; val agents=remember(revision){db.agents()}; val agent=agents.firstOrNull{it.id==agentId}?:agents.first()
    var history by remember(agentId,revision){mutableStateOf(db.messages(agent.id))}; var input by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}; var error by remember{mutableStateOf("")}; var menu by remember{mutableStateOf(false)}; var clearConfirm by remember{mutableStateOf(false)}
    var team by remember{mutableStateOf(false)}; var teamIds by remember{mutableStateOf(setOf(agent.id))}
    val scope= rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)){Text("AnyModelBot",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("Mobile AI workspace",color=Color.LightGray,style=MaterialTheme.typography.labelSmall)}
            Box { TextButton(onClick={menu=true}){Text(agent.name);Icon(Icons.Default.ExpandMore,null)}
                DropdownMenu(expanded=menu,onDismissRequest={menu=false}){agents.forEach{a->DropdownMenuItem(text={Text(a.name)},onClick={onAgent(a.id).also{menu=false}})}}
            }
            IconButton(onClick={clearConfirm=true},enabled=history.isNotEmpty()&&!busy){Icon(Icons.Default.DeleteSweep,"Clear conversation",tint=Color.LightGray)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(selected=!team,onClick={team=false},label={Text("Single")})
            FilterChip(selected=team,onClick={team=true},label={Text("Team run")})
        }
        if(team) {
            Text("Select agents. Each agent makes a separate model request and may incur charges.",color=Color(0xFFFFD180),style=MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { agents.forEach{a->FilterChip(selected=a.id in teamIds,onClick={teamIds=if(a.id in teamIds) teamIds-a.id else teamIds+a.id},label={Text(a.name)})} }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            if(history.isEmpty()) item { Card(colors=CardDefaults.cardColors(containerColor=panel)){Column(Modifier.padding(16.dp)){Text("Start a conversation",fontWeight=FontWeight.Bold);Text("Add your provider key in Settings to begin.",color=Color.LightGray)}} }
            items(history){m->Column(Modifier.fillMaxWidth(),horizontalAlignment=if(m.role=="user") Alignment.End else Alignment.Start){
                Text(if(m.role=="user") "YOU" else agent.name.uppercase(),color=blue,style=MaterialTheme.typography.labelSmall)
                Surface(color=if(m.role=="user") Color(0xFF20395D) else panel,shape=RoundedCornerShape(14.dp)){Text(m.content,Modifier.padding(12.dp),color=Color.White)}
            }}
            if(busy)item{Text("Thinking…",color=blue)}
        }
        if(error.isNotBlank())Text(error,color=Color(0xFFFFB4AB),style=MaterialTheme.typography.bodySmall)
        Row(verticalAlignment=Alignment.Bottom) {
            OutlinedTextField(input,{input=it},Modifier.weight(1f),placeholder={Text("Message your agent…")},maxLines=5)
            IconButton(enabled=!busy&&input.isNotBlank(),onClick={
                val prompt=input.trim();input="";busy=true;error=""
                scope.launch {
                    try {
                        val prefs=ctx.getSharedPreferences("provider_settings",0)
                        val cfg=ProviderConfig(prefs.getString("provider","OpenAI-compatible")?:"OpenAI-compatible",prefs.getString("base_url","https://api.openai.com/v1")?:"https://api.openai.com/v1",prefs.getString("model","gpt-4o-mini")?:"gpt-4o-mini",sec.readApiKey())
                        db.addMessage(agent.id,"user",prompt)
                        if(!team) {
                            val old=db.messages(agent.id).dropLast(1).takeLast(20)
                            val system=agent.prompt+"\n"+db.memories(agent.id)+"\n"+db.skillText()
                            val agentCfg=if(agent.model.isBlank()) cfg else cfg.copy(model=agent.model)
                            val answer=AiClient().complete(agentCfg,system,old,prompt)
                            db.addMessage(agent.id,"assistant",answer)
                        } else {
                            val selected=agents.filter{it.id in teamIds}.ifEmpty{listOf(agent)}.take(5)
                            val contributions=mutableListOf<String>()
                            for(member in selected) {
                                val promptForAgent="User request: "+prompt+"\nPrevious team contributions:\n"+contributions.joinToString("\n\n")
                                val memberCfg=if(member.model.isBlank()) cfg else cfg.copy(model=member.model)
                                val answer=AiClient().complete(memberCfg,member.prompt,emptyList(),promptForAgent)
                                contributions += member.name+": "+answer
                                db.addMessage(member.id,"assistant",answer)
                            }
                            db.addMessage(agent.id,"assistant",contributions.joinToString("\n\n"))
                        }
                        history=db.messages(agent.id);changed()
                    } catch(e:Exception){error=e.message?:"Request failed."} finally{busy=false}
                }
            }){Icon(Icons.Default.Send,"Send",tint=blue)}
        }
    }
    if(clearConfirm) AlertDialog(
        onDismissRequest={clearConfirm=false},
        title={Text("Clear conversation?")},
        text={Text("This permanently deletes the local chat history for " + agent.name + ". Saved memories are kept.")},
        confirmButton={TextButton(onClick={db.clearMessages(agent.id);history=emptyList();clearConfirm=false;changed()}){Text("Clear")}},
        dismissButton={TextButton(onClick={clearConfirm=false}){Text("Cancel")}}
    )
}

@Composable private fun AgentsPage(db:AppDatabase,active:Long,onSelect:(Long)->Unit,revision:Int,changed:()->Unit) {
    val agents=remember(revision){db.agents()}
    var add by remember{mutableStateOf(false)}
    var name by remember{mutableStateOf("")}
    var prompt by remember{mutableStateOf("")}
    var modelOverride by remember{mutableStateOf("")}
    var editing by remember{mutableStateOf<Agent?>(null)}
    var deleting by remember{mutableStateOf<Agent?>(null)}
    var editName by remember{mutableStateOf("")}
    var editPrompt by remember{mutableStateOf("")}
    var editModel by remember{mutableStateOf("")}
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically){Text("Your agents",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.weight(1f));Button(onClick={add=true}){Icon(Icons.Default.Add,null);Text("New")}}
        Text("Separate personas and conversation histories.",color=Color.LightGray)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(agents){a->
            Card(Modifier.fillMaxWidth().clickable{onSelect(a.id)},colors=CardDefaults.cardColors(containerColor=panel)){
                Column(Modifier.padding(14.dp)){
                    Row{Text(a.name,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));if(a.id==active)Text("ACTIVE",color=blue)}
                    Text(a.prompt,color=Color.LightGray,maxLines=2)
                    Text("Model: "+a.model.ifBlank{"Use global model"},color=blue,style=MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick={editing=a;editName=a.name;editPrompt=a.prompt;editModel=a.model}) { Icon(Icons.Default.Edit,null);Text("Edit") }
                        TextButton(onClick={deleting=a},enabled=agents.size>1) { Icon(Icons.Default.Delete,null);Text("Delete") }
                    }
                }
            }
        }}
    }
    if(add)AlertDialog(onDismissRequest={add=false},title={Text("Create agent")},text={Column{
        OutlinedTextField(name,{name=it},label={Text("Name")});OutlinedTextField(prompt,{prompt=it},label={Text("Personality / instructions")},minLines=3)
        OutlinedTextField(modelOverride,{modelOverride=it},label={Text("Model ID override (optional)")},singleLine=true)
    }},confirmButton={TextButton(onClick={if(name.isNotBlank()&&prompt.isNotBlank()){db.addAgent(name.trim(),prompt.trim(),modelOverride.trim());name="";prompt="";modelOverride="";add=false;changed()}}){Text("Create")}},dismissButton={TextButton(onClick={add=false}){Text("Cancel")}})
    editing?.let { target ->
        AlertDialog(onDismissRequest={editing=null},title={Text("Edit agent")},text={Column{
            OutlinedTextField(editName,{editName=it},label={Text("Name")})
            OutlinedTextField(editPrompt,{editPrompt=it},label={Text("Personality / instructions")},minLines=3)
            OutlinedTextField(editModel,{editModel=it},label={Text("Model ID override (optional)")},singleLine=true)
        }},confirmButton={TextButton(onClick={if(editName.isNotBlank()&&editPrompt.isNotBlank()){db.updateAgent(target.id,editName.trim(),editPrompt.trim(),editModel.trim());editing=null;changed()}}){Text("Save")}},dismissButton={TextButton(onClick={editing=null}){Text("Cancel")}})
    }
    deleting?.let { target ->
        AlertDialog(onDismissRequest={deleting=null},title={Text("Delete " + target.name + "?")},text={Text("This also deletes this agent's local chat history and saved memories.")},confirmButton={TextButton(onClick={val next=db.deleteAgent(target.id);if(next!=null&&target.id==active)onSelect(next);deleting=null;changed()}){Text("Delete")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}})
    }
}

@Composable private fun SkillsPage(db:AppDatabase,revision:Int,changed:()->Unit) {
    val ctx=LocalContext.current;val skills=remember(revision){db.skills()};var status by remember{mutableStateOf("Import a SKILL.md or text file. Imported instructions are included in agent context.")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->if(uri!=null)try{
        val content=ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()}.orEmpty()
        if(content.isNotBlank()){db.addSkill(uri.lastPathSegment?.substringAfterLast('/')?:"Imported skill",content);status="Skill imported.";changed()}
    }catch(e:Exception){status="Import failed: "+(e.message?:"unknown error")}}
    Column(Modifier.fillMaxSize().padding(16.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){Text("Skills library",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.weight(1f));Button(onClick={picker.launch(arrayOf("text/*","application/octet-stream"))}){Icon(Icons.Default.FileOpen,null);Text("Import")}}
        Text(status,color=Color.LightGray);Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(skills){s->Card(colors=CardDefaults.cardColors(containerColor=panel)){Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.Extension,null,tint=blue);Spacer(Modifier.width(10.dp));Text(s.name,Modifier.weight(1f));Switch(checked=s.enabled,onCheckedChange={db.setSkillEnabled(s.id,it);changed()});IconButton(onClick={db.deleteSkill(s.id);changed()}){Icon(Icons.Default.Delete,"Delete skill",tint=Color.LightGray)}}}}}
    }
}

@Composable private fun MemoryPage(db:AppDatabase,activeAgent:Long,revision:Int,changed:()->Unit) {
    val agents=remember(revision){db.agents()}
    var selectedAgent by remember(activeAgent){mutableLongStateOf(activeAgent)}
    val agent=agents.firstOrNull{it.id==selectedAgent} ?: agents.first()
    val memories=remember(selectedAgent,revision){db.memoryItems(agent.id)}
    var draft by remember(selectedAgent){mutableStateOf("")}
    var menu by remember{mutableStateOf(false)}
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Agent memory",style=MaterialTheme.typography.headlineSmall)
        Text("Saved notes are added to this agent's context when you chat.",color=Color.LightGray)
        Spacer(Modifier.height(10.dp))
        Box {
            OutlinedButton(onClick={menu=true}) { Text(agent.name); Icon(Icons.Default.ExpandMore,null) }
            DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                agents.forEach { item -> DropdownMenuItem(text={Text(item.name)},onClick={selectedAgent=item.id;menu=false}) }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(draft,{draft=it},Modifier.fillMaxWidth(),label={Text("New memory")},minLines=2,maxLines=4)
        Button(onClick={if(draft.isNotBlank()){db.addMemory(agent.id,draft.trim());draft="";changed()}},enabled=draft.isNotBlank(),modifier=Modifier.fillMaxWidth()) { Text("Save memory") }
        Spacer(Modifier.height(12.dp))
        if(memories.isEmpty()) Text("No saved memories for this agent yet.",color=Color.LightGray)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(memories) { item ->
                Card(colors=CardDefaults.cardColors(containerColor=panel)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(item.content,Modifier.weight(1f),color=Color.White)
                        IconButton(onClick={db.deleteMemory(item.id);changed()}) { Icon(Icons.Default.Delete,"Delete memory",tint=Color.LightGray) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun SettingsPage(provider:String,setProvider:(String)->Unit,base:String,setBase:(String)->Unit,model:String,setModel:(String)->Unit,key:String,setKey:(String)->Unit) {
    val ctx=LocalContext.current
    val uriHandler=LocalUriHandler.current
    val prefs=remember{ctx.getSharedPreferences("provider_settings",0)}
    var expanded by remember{mutableStateOf(false)}
    var testing by remember{mutableStateOf(false)}
    var testResult by remember{mutableStateOf("")}
    val scope= rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Model provider",style=MaterialTheme.typography.headlineSmall)
        Text("Free setup: Gemini offers a free API tier for eligible models, subject to usage limits. Your own key is required.",color=Color.LightGray)
        Spacer(Modifier.height(12.dp))
        ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}) {
            OutlinedTextField(provider,{},Modifier.menuAnchor().fillMaxWidth(),readOnly=true,label={Text("API format")},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded)})
            ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                listOf("Gemini","OpenAI-compatible","Anthropic").forEach{item->DropdownMenuItem(text={Text(item)},onClick={
                    setProvider(item);prefs.edit().putString("provider",item).apply()
                    when(item) {
                        "Anthropic" -> { if(base=="https://generativelanguage.googleapis.com/v1beta"||base=="https://api.openai.com/v1")setBase("https://api.anthropic.com/v1"); if(model=="gpt-4o-mini"||model.startsWith("gemini-"))setModel("claude-3-5-haiku-latest") }
                        "Gemini" -> { setBase("https://generativelanguage.googleapis.com/v1beta"); if(model=="gpt-4o-mini"||model.startsWith("claude-"))setModel("gemini-2.5-flash-lite") }
                        else -> { if(base=="https://api.anthropic.com/v1"||base=="https://generativelanguage.googleapis.com/v1beta")setBase("https://api.openai.com/v1"); if(model.startsWith("gemini-")||model.startsWith("claude-"))setModel("gpt-4o-mini") }
                    }
                    testResult="";expanded=false
                })}
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(base,{setBase(it);prefs.edit().putString("base_url",it).apply()},Modifier.fillMaxWidth(),label={Text("API base URL")},singleLine=true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(model,{setModel(it);prefs.edit().putString("model",it).apply()},Modifier.fillMaxWidth(),label={Text("Model ID")},singleLine=true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(key,setKey,Modifier.fillMaxWidth(),label={Text("Your API key")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
        if(provider=="Gemini") {
            Spacer(Modifier.height(6.dp))
            Text("Free-tier model preset: gemini-2.5-flash-lite",color=blue,style=MaterialTheme.typography.labelSmall)
            Text("Create your own key in Google AI Studio. Do not use a key shared publicly or paste it into GitHub.",color=Color.LightGray,style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={uriHandler.openUri("https://aistudio.google.com/app/apikey")}) { Text("Open Google AI Studio") }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors=CardDefaults.cardColors(containerColor=panel)){Column(Modifier.padding(14.dp)){
            Text("Provider examples",fontWeight=FontWeight.Bold)
            Text("OpenAI-compatible: https://api.openai.com/v1",color=Color.LightGray)
            Text("DeepSeek: https://api.deepseek.com/v1",color=Color.LightGray)
            Text("OpenRouter: https://openrouter.ai/api/v1",color=Color.LightGray)
            Text("Anthropic: https://api.anthropic.com/v1",color=Color.LightGray)
            Text("Gemini: https://generativelanguage.googleapis.com/v1beta",color=Color.LightGray)
            Text("Free tiers have quotas and may change. Check the provider's terms and eligibility.",color=Color.LightGray)
        }}
        Spacer(Modifier.height(12.dp))
        Button(onClick={
            prefs.edit().putString("provider",provider).putString("base_url",base).putString("model",model).apply()
            testResult="Settings saved."
        },Modifier.fillMaxWidth()){Text("Save settings")}
        Spacer(Modifier.height(8.dp))
        OutlinedButton(enabled=!testing&&key.isNotBlank(),onClick={
            testing=true;testResult="Testing connection…"
            scope.launch {
                try {
                    val answer=AiClient().complete(ProviderConfig(provider,base,model,key),"Reply with exactly: Connection successful.",emptyList(),"Test connection")
                    testResult="Connected. Model replied: "+answer.take(160)
                } catch(e:Exception) { testResult="Connection failed: "+(e.message?: "Unknown error").take(240) }
                finally { testing=false }
            }
        },modifier=Modifier.fillMaxWidth()){Text(if(testing)"Testing…" else "Test connection")}
        if(testResult.isNotBlank()) Text(testResult,color=if(testResult.startsWith("Connected")) Color(0xFF8BE9A8) else Color.LightGray,style=MaterialTheme.typography.bodySmall)
    }
}