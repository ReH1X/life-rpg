package dev.liferpg.pilot;
import java.nio.file.*;
import java.util.zip.*;
import java.io.*;
class SkillCheck {
    static byte[] edit(byte[] bytes,String file,String key,String replacement)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(bytes));ZipOutputStream zip=new ZipOutputStream(out)){
            ZipEntry e;
            while((e=in.getNextEntry())!=null){
                String name=e.getName();
                String data=new String(in.readAllBytes(),"UTF-8");
                if(name.equals(file)){
                    assert data.contains(key);
                    if(key.isEmpty())name=replacement;else data=data.replace(key,replacement);
                }
                zip.putNextEntry(new ZipEntry(name));zip.write(data.getBytes("UTF-8"));zip.closeEntry();
            }
        }
        return out.toByteArray();
    }
    static void refuse(byte[] data)throws Exception{
        try{new SkillPack(data);throw new AssertionError();}catch(IllegalArgumentException expected){}
    }
    public static void main(String[] args)throws Exception{
        SkillPack chess=new SkillPack(Files.readAllBytes(Paths.get("app/src/main/assets/chess.lrskill")));
        SkillRun course=new SkillRun(chess,"{\"active\":true}");
        assert chess.nodes.size()==10;
        for(int i=1;i<=200;i++){
            org.json.JSONObject lesson=course.next();
            assert lesson.getInt("day")==i;
            assert lesson.getJSONObject("chess").getJSONArray("steps").length()>1;
            course.log("day"+i,lesson.getString("id"),60,true);
        }
        assert course.count()==200&&course.next()==null;
        System.out.println("Chess pack and 200 completions OK");

        byte[] raw=Files.readAllBytes(Paths.get(args[0]));
        SkillPack p=new SkillPack(raw);
        assert p.quests.size()==30&&p.nodes.size()==9&&p.goal==60;
        assert p.compare(p.version)==0&&p.compare("1.1.0")<0&&p.compare("0.9.9")>0;
        SkillRun r=new SkillRun(p,"{}");r.s.put("active",true);
        r.log("a","q01",25,false);
        r=new SkillRun(p,r.s.toString());
        r.log("b","q01",35,true);
        assert !r.s.has("units")&&r.count()==1&&r.next().getString("id").equals("q02");
        try{r.log("b","q01",35,true);throw new AssertionError();}catch(IllegalArgumentException ok){}
        r.log("b","q02",90,false);
        r.s.put("rank",5).put("attempt","legacy").put("units",999999);
        SkillPack update=new SkillPack(edit(raw,"manifest.json",p.version,"1.1.0"));
        SkillRun saved=new SkillRun(update,r.s.toString());
        assert saved.count()==1&&saved.next().getString("id").equals("q02");
        assert saved.s.optInt("time:q02")==90;
        for(int i=1;i<30;i++){
            saved.log("b",saved.next().getString("id"),0,true);
            saved=new SkillRun(update,saved.s.toString());
            assert saved.count()==i+1;
        }
        assert saved.next()==null && saved.s.optLong("units")==999999;
        assert saved.s.optInt("day:b")==125;
        try{saved.log("b","q30",1,true);throw new AssertionError();}catch(IllegalArgumentException ok){}
        refuse(edit(raw,"README.txt","","../README.txt"));
        refuse(edit(raw,"README.txt","LIFE RPG","a".repeat(800000)));
        refuse(edit(raw,"manifest.json","schemaVersion\": 1","schemaVersion\": 2"));
        refuse(edit(raw,"practice.json","after\": []","after\": [\"q02\"]"));
        refuse(edit(raw,"practice.json","after\": []","after\": [\"unknown\"]"));
        raw[raw.length-22]=0;
        try{new SkillPack(raw);throw new AssertionError();}catch(IllegalArgumentException ok){}
        SkillRun focus=new SkillRun(p,"{}");focus.s.put("active",true);
        focus.log("today","q01",25,true);focus.log("today","q02",34,false);
        assert !focus.dailyMet("today");
        focus.log("today","q02",1,false);
        assert focus.dailyMet("today")&&!focus.dailyMet("tomorrow")&&focus.count()==1;
        while(focus.next()!=null)focus.log("today",focus.next().optString("id"),0,true);
        assert focus.count()==30&&new SkillRun(focus.p,focus.s.toString()).next()==null;
        assert StepSource.estimate(3000,"today","today","")==0;
        assert StepSource.estimate(3000,"today","","today")==0;
        assert StepSource.estimate(3000,"tomorrow","today","today")==3000;
  System.out.println("Bookcraft OK");
    }
}
