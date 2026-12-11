<?xml version="1.0" encoding="UTF-8"?>
<!--

    Copyright (C) 2026 Philip Helger (www.helger.com)
    philip[at]helger[dot]com

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

            http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.

-->
<schema xmlns="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt2">
  <ns prefix="o" uri="urn:example:orders" />
  <ns prefix="xs" uri="http://www.w3.org/2001/XMLSchema" />
  <let name="currencies" value="('EUR', 'USD', 'GBP')" />
  <pattern id="order">
    <rule context="/o:Orders">
      <assert id="ORD-01" test="count(o:Order) &gt; 0">At least one order is required</assert>
    </rule>
    <rule context="o:Order">
      <let name="lineSum" value="sum(o:Line/o:Amount)" />
      <assert id="ORD-02" test="o:Total = $lineSum">The total must equal the sum of the lines</assert>
      <assert id="ORD-03" test="o:Currency = $currencies">Unknown currency</assert>
      <report test="count(o:Line) &gt; 3">Many lines</report>
    </rule>
  </pattern>
  <pattern id="line">
    <rule context="o:Line">
      <assert id="LIN-01" test="xs:decimal(o:Amount) &gt; 0">The amount must be positive</assert>
      <assert id="LIN-02" test="not(//o:Line[o:ID = current()/o:ID][. != current()])">Line IDs must be unique</assert>
    </rule>
    <rule context="o:Line[o:ID]">
      <assert id="LIN-03" test="false()">Never fires - every line is taken by the first rule of the pattern</assert>
    </rule>
  </pattern>
  <pattern>
    <rule context="o:Order/@status">
      <assert test=". = ('open', 'closed')">Unknown status</assert>
    </rule>
  </pattern>
</schema>
