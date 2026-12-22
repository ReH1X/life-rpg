package dev.liferpg.pilot;

import org.json.*;
import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

final class SkillPack {
    final String id,version,title,description,author;
    final JSONObject skill,practice;
    final Map<String,JSONObject> quests,nodes,sources;
    final int goal;
    static void check(boolean ok,String msg){if(!ok)throw new IllegalArgumentException(msg);}
    static String field(JSONObject obj,String k)throws JSONException{
        Object x=obj.get(k);
        check(x instanceof String && !((String)x).trim().isEmpty() && x.toString().length()<=4096,"Неверное поле "+k);
        return x.toString().trim();
    }
    static String id(JSONObject o)throws JSONException{
        String value=field(o,"id");
        check(value.matches("[a-zA-Z0-9_-][a-zA-Z0-9_.-]{0,95}")&&value.equals(o.getString("id")),"Неверный ID");
        return value;
    }
    static int num(JSONObject o,String key,int max)throws JSONException{
        Object n=o.get(key);
        check(n instanceof Integer && (Integer)n>0 && (Integer)n<=max,"Неверное число "+key);
        return (Integer)n;
    }
    static byte[] read(InputStream in,int max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[4096];int n;
        while((n=in.read(buf))!=-1){
            check(n<=max-out.size(),"Слишком большой пакет");
            out.write(buf,0,n);
        }
        return out.toByteArray();
    }
    static JSONObject json(String s)throws JSONException{
        int depth=0;boolean quoted=false;
        for(int i=0;i<s.length();i++){
            char ch=s.charAt(i);
            if(quoted && ch=='\\'){i++;continue;}
            if(ch=='"')quoted=!quoted;
            if(quoted)continue;
            if(ch=='{'||ch=='[')check(++depth<=32,"Слишком глубокий JSON");
            if(ch=='}'||ch==']')check(--depth>=0,"Повреждён JSON");
        }
        check(depth==0 && !quoted,"Повреждён JSON");
        JSONTokener t=new JSONTokener(s);
        JSONObject obj=new JSONObject(t);
        check(t.nextClean()==0,"Лишние данные в JSON");
        return obj;
    }
    static Map<String,JSONObject> index(JSONArray a)throws JSONException{
        Map<String,JSONObject> map=new LinkedHashMap<>();
        check(a.length()<=1000,"Слишком много элементов");
        for(int i=0;i<a.length();i++){
            JSONObject item=a.getJSONObject(i);
            check(map.put(id(item),item)==null,"Повтор ID");
        }
        return map;
    }
    static void refs(JSONArray list,Map<String,JSONObject> map)throws JSONException{
        for(int i=0;i<list.length();i++)check(map.containsKey(list.getString(i)),"Не найдена ссылка "+list.getString(i));
    }
    static void graph(Map<String,JSONObject> map,String key)throws JSONException{
        check(!map.isEmpty(),"Ветка пуста");
        Map<String,Integer> incoming=new HashMap<>();
        Map<String,List<String>> out=new HashMap<>();
        ArrayDeque<String> ready=new ArrayDeque<>();
        for(String id:map.keySet()){
            JSONObject item=map.get(id);field(item,"title");
            JSONArray links=item.getJSONArray(key);
            refs(links,map);incoming.put(id,links.length());
            if(links.length()==0)ready.add(id);
            for(int j=0;j<links.length();j++)out.computeIfAbsent(links.getString(j),k->new ArrayList<>()).add(id);
        }
        int count=0;
        while(!ready.isEmpty()){
            String id=ready.remove();count++;
            if(out.containsKey(id))for(String to:out.get(id)){
                int n=incoming.get(to)-1;incoming.put(to,n);if(n==0)ready.add(to);
            }
        }
        check(count==map.size(),"Цикл в зависимостях");
    }
    int compare(String other){
        String[] a=version.split("[.]"),b=other.split("[.]");
        for(int i=0;i<3;i++){int c=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));if(c!=0)return c;}
        return 0;
    }
    SkillPack(byte[] bytes)throws Exception{
        check(bytes.length>=22 && bytes.length<=524288,"Нужен файл .lrskill до 512 КиБ");
        int end=bytes.length-22;
        check(bytes[end]==80 && bytes[end+1]==75 && bytes[end+2]==5 && bytes[end+3]==6,"Архив повреждён или имеет неподдерживаемый формат");
        Map<String,String> files=new HashMap<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){
            ZipEntry e;int left=786432;
            while((e=zip.getNextEntry())!=null){
                String path=e.getName();
                check(path.matches("[A-Za-z0-9_-]{1,80}[.](json|txt)")&&!files.containsKey(path)&&files.size()<5,"Недопустимый путь или повтор файла");
                byte[] raw=read(zip,left);left-=raw.length;
                files.put(path,StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString());
            }
        }
        check(files.size()>=4 && files.containsKey("manifest.json"),"Неполный комплект файлов");
        JSONObject m=json(files.get("manifest.json")),paths=m.getJSONObject("files");
        check("lrskill".equals(field(m,"format"))&&num(m,"schemaVersion",1)==1,"Нужен .lrskill версии схемы 1");
        Set<String> used=new HashSet<>();used.add("manifest.json");
        for(String key:new String[]{"skill","practice","tests","guide"}){
            if(key.equals("tests")&&!paths.has(key))continue; // Legacy payload is ignored.
            String name=field(paths,key);
            check(files.containsKey(name)&&used.add(name)&&name.endsWith(key.equals("guide")?".txt":".json"),"Ошибка списка файлов");
        }
        id=id(m);version=field(m,"version");title=field(m,"title");description=field(m,"description");author=field(m,"author");
        check(version.matches("(0|[1-9][0-9]{0,7})([.](0|[1-9][0-9]{0,7})){2}"),"Нужна версия вида 1.0.0");
        skill=json(files.get(paths.getString("skill")));
        practice=json(files.get(paths.getString("practice")));
        check(used.size()==files.size(),"Лишний файл");
        check(title.equals(field(skill,"title")),"Названия расходятся");
        nodes=index(skill.getJSONArray("nodes"));quests=index(practice.getJSONArray("quests"));sources=index(skill.getJSONArray("sources"));
        graph(nodes,"requires");graph(quests,"after");
        for(JSONObject n:nodes.values())field(n,"lesson");
        for(JSONObject q:quests.values()){
            check(nodes.containsKey(field(q,"node")),"Не найдена специализация");
            field(q,"action");field(q,"doneWhen");num(q,"minutes",1440);num(q,"day",10000);
            check(Arrays.asList("practice","correction").contains(field(q,"mode")),"Неизвестный тип практики");
        }
        goal=num(practice.getJSONObject("schedule"),"activeMinutes",1440);
        check(skill.getJSONObject("dependencies").getJSONArray("required").length()==0,"Обязательные внешние ветки пока не поддерживаются");
    }
}
