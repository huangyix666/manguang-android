package app.manguang.reader;

import org.json.JSONObject;
import org.jsoup.Jsoup;

class VideoSources {
    public static void main(String[] args) throws Exception {
        String address="https://ms18comic-2.iiooxx.rocks/path/v.mp4?one=1&two=2";
        String tag="<video id=vplayer><source src='"+address+"'></video>";
        String cos="<script>var video=document.getElementById('vplayer');hls.loadSource(\"https://cosr-wac.cc/test.m3u8\");</script>";
        String html="<div class='modal in' id=bouns-popup aria-hidden=false></div>"+tag+cos;
        JSONObject result=VideoDetail.sources(Jsoup.parse(html));
        if(!result.getString("mp4").equals(address)||!result.has("hls"))throw new AssertionError(result);
        for(String blocked:new String[]{"<form id=challenge-form></form>"+html,
                "<div class='modal in' aria-hidden=false></div>"+html,
                tag.replace("https:","http:"),tag.replace(".rocks",".rocks.invalid"),
                tag.replace(".rocks",".rocks@localhost"),tag.replace("vplayer","ad"),
                tag.replace("mp4","js"),tag.replace(".rocks",".rocks:123")})
            if(VideoDetail.sources(Jsoup.parse(blocked)).length()!=0)throw new AssertionError(blocked);
        StringBuilder cards=new StringBuilder("<section id=related_videos>");
        for(int i=0;i<16;i++)cards.append("<a href='/video/"+i+"'><img alt='sample'></a>");
        if(VideoDetail.parse(Jsoup.parse(cards.toString()),0,"https://comic18j-kiki.com")
            .getJSONArray("related").length()!=16)throw new AssertionError();
        System.out.println("Video sources and related cards OK");
    }
}
