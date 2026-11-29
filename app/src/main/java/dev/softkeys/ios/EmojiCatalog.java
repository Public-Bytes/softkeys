package dev.softkeys.ios;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Unicode catalog with device glyph filtering, named categories and tone variants. */
final class EmojiCatalog {
    static final String[] NAMES={"Recent","Smileys","People","Animals","Food","Travel","Activities","Objects","Symbols","Flags"};
    static final String[] ICONS={"◷","😀","👋","🐻","🍎","🚗","⚽","💡","❤️","🏁"};
    static final class Item {
        final String emoji,name;final int category;final List<String> variants=new ArrayList<>();
        Item(String emoji,String name,int category){this.emoji=emoji;this.name=name;this.category=category;}
    }
    final List<Item> items=new ArrayList<>();final Map<String,Item> byEmoji=new HashMap<>();
    EmojiCatalog(Context context) throws IOException {
        Paint glyph=new Paint();glyph.setTextSize(32);int category=1;
        Map<String,Item> bases=new HashMap<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(context.getAssets().open("emoji-test.txt"),StandardCharsets.UTF_8))) {
            String line;
            while((line=in.readLine())!=null) {
                if(line.startsWith("# group:")) {String group=line.substring(8).trim();category=switch(group){case "Smileys & Emotion"->1;case "People & Body"->2;case "Animals & Nature"->3;case "Food & Drink"->4;case "Travel & Places"->5;case "Activities"->6;case "Objects"->7;case "Symbols"->8;case "Flags"->9;default->-1;};continue;}
                if(category<0||!line.contains("; fully-qualified"))continue;
                String[] parts=line.split("#",2);String hex=parts[0].substring(0,parts[0].indexOf(';')).trim();StringBuilder emoji=new StringBuilder(),base=new StringBuilder();boolean tone=false;
                for(String cp:hex.split("\\s+")){int point=Integer.parseInt(cp,16);emoji.appendCodePoint(point);if(point>=0x1f3fb&&point<=0x1f3ff)tone=true;else base.appendCodePoint(point);}
                String value=emoji.toString();if(!glyph.hasGlyph(value))continue;
                String name=parts[1].trim().replaceFirst("^\\S+ E[0-9.]+ ","");
                if(tone){Item parent=bases.get(base.toString());if(parent==null)parent=bases.get(base+"\uFE0F");if(parent!=null)parent.variants.add(value);continue;}
                Item item=new Item(value,name,category);items.add(item);byEmoji.put(value,item);bases.put(value,item);
            }
        }
        for(Item item:items)for(String variant:item.variants)byEmoji.put(variant,item);
    }
    List<Item> select(int category,String query,SharedPreferences prefs) {
        List<Item> result=new ArrayList<>();String search=query.toLowerCase(Locale.US).trim();
        if(!search.isEmpty())return search(search);
        if(category==0){for(String value:prefs.getString("recentEmoji","😂\n❤️\n👍\n😊\n😭\n🙏\n🔥\n🎉").split("\n")){Item item=byEmoji.get(value);if(item!=null)result.add(new Item(value,item.name,item.category));}return result;}
        for(Item item:items)if(item.category==category)result.add(item);return result;
    }
    /**
     * Everyday search words that the official names miss, such as "car" for the emoji named
     * "automobile" or "lol" for "face with tears of joy". Each word lists emoji in order.
     */
    private static final String[][] ALIASES={
        {"car","🚗 🚙 🏎️ 🚓 🚕"},{"heart","❤️ 💕 💖 💙 💚 💛 💜 🖤"},{"love","❤️ 😍 🥰 😘 💕"},{"laugh","😂 🤣 😆 😄"},
        {"lol","😂 🤣"},{"haha","😂 🤣 😆"},{"cry","😭 😢 🥲"},{"sad","😢 😭 😞 🙁"},{"happy","😊 😄 😁 🙂 🥳"},
        {"smile","😊 🙂 😄 😁"},{"thanks","🙏 🙌"},{"please","🙏"},{"pray","🙏"},{"ok","👌 👍"},{"okay","👌 👍"},
        {"yes","👍 ✅"},{"like","👍 ❤️"},{"good","👍 👌"},{"no","👎 🙅 ❌"},{"bad","👎"},{"fire","🔥"},{"lit","🔥"},
        {"hot","🔥 🥵"},{"party","🎉 🥳 🎊"},{"celebrate","🎉 🥳 🍾"},{"cool","😎 🆒"},{"kiss","😘 💋"},
        {"wow","😮 😲 🤩"},{"shock","😱 😮"},{"angry","😠 😡 🤬"},{"mad","😠 😡"},{"think","🤔"},{"hmm","🤔"},
        {"eyes","👀"},{"look","👀"},{"clap","👏"},{"hi","👋"},{"hello","👋"},{"bye","👋"},{"wave","👋"},
        {"dog","🐶 🐕"},{"cat","🐱 🐈"},{"beer","🍺 🍻"},{"drink","🍺 🍷 🍸 🥤"},{"coffee","☕"},{"money","💰 💵 🤑"},
        {"done","✅"},{"check","✅ ✔️"},{"sleep","😴 💤"},{"tired","😴 😩"},{"sick","🤒 🤢 🤮"},{"dead","💀"},
        {"strong","💪"},{"shrug","🤷"},{"facepalm","🤦"},{"birthday","🎂 🥳 🎉"},{"gift","🎁"},{"flower","🌸 🌹 🌷"},
        {"plane","✈️"},{"home","🏠"},{"music","🎵 🎶"},{"eyeroll","🙄"},{"silly","🤪 😜"},{"crazy","🤪"},
        {"nervous","😬 😅"},{"oops","😬 🙈"},{"sorry","😔 🙏"},{"hug","🤗"},{"sun","☀️ 🌞"},{"star","⭐ 🌟"}};

    /**
     * Emoji that match a search, best first. An everyday word from ALIASES comes first. Then
     * come names where every search word is a whole word, such as "police car" for "car", and
     * then names where every search word starts a word, such as "carrot". The last search
     * word may be unfinished, so it only has to start a word. With no such match, names that
     * contain the search anywhere are returned.
     */
    List<Item> search(String query){
        String[] words=query.toLowerCase(Locale.US).trim().split("\\s+");
        String joined=String.join(" ",words);
        LinkedHashSet<Item> result=new LinkedHashSet<>();
        for(String[] alias:ALIASES)if(alias[0].equals(joined))for(String e:alias[1].split(" ")){Item item=byEmoji.get(e);if(item!=null)result.add(item);}
        List<Item> whole=new ArrayList<>(),prefix=new ArrayList<>(),anywhere=new ArrayList<>();
        for(Item item:items){
            String name=item.name.toLowerCase(Locale.US);
            String[] parts=name.split("[\\s:,\\-]+");
            boolean exact=true,starts=true;
            for(int i=0;i<words.length;i++){
                boolean equal=false,begins=false;
                for(String part:parts){if(part.equals(words[i]))equal=true;if(part.startsWith(words[i]))begins=true;}
                if(!equal&&!(i==words.length-1&&begins))exact=false;
                if(!begins)starts=false;
            }
            if(exact&&Arrays.stream(words).allMatch(w->Arrays.asList(parts).contains(w)))whole.add(item);
            else if(starts)prefix.add(item);
            else if(name.contains(joined))anywhere.add(item);
        }
        result.addAll(whole);result.addAll(prefix);
        if(result.isEmpty())result.addAll(anywhere);
        return new ArrayList<>(result);
    }
    void used(String value,SharedPreferences prefs){LinkedHashSet<String> recent=new LinkedHashSet<>();recent.add(value);recent.addAll(Arrays.asList(prefs.getString("recentEmoji","").split("\n")));recent.remove("");List<String> ordered=new ArrayList<>(recent);prefs.edit().putString("recentEmoji",String.join("\n",ordered.subList(0,Math.min(40,ordered.size())))).apply();}
}
