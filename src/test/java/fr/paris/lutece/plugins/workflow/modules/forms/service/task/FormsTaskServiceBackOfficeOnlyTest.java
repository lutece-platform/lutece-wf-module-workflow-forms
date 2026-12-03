/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.service.task;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The pages of the complete and resubmit tasks are front office pages: a question displayed in the back office only is never part of the
 * questions they read and write, even when the agent chose it
 */
public class FormsTaskServiceBackOfficeOnlyTest extends LuteceTestCase
{
    private static Question question( int nId, boolean bOnlyDisplayInBack )
    {
        Entry entry = new Entry( );
        entry.setIdEntry( nId );
        entry.setOnlyDisplayInBack( bOnlyDisplayInBack );
        Question question = new Question( );
        question.setId( nId );
        question.setEntry( entry );
        return question;
    }

    @Test
    public void testBackOfficeOnlyQuestionIsLeftOut( )
    {
        // ids without any control in the database: only the filtering of the chosen questions is at stake here
        List<Question> listExpanded = new FormsTaskService( ).expandWithConditionalTargetQuestions( List.of( question( 990001, false ),
                question( 990002, true ) ) );

        assertEquals( List.of( 990001 ), listExpanded.stream( ).map( Question::getId ).collect( Collectors.toList( ) ) );
    }

    @Test
    public void testOnlyDisplayedInBackOffice( )
    {
        assertTrue( FormsTaskService.isOnlyDisplayedInBackOffice( question( 1, true ) ) );
        assertFalse( FormsTaskService.isOnlyDisplayedInBackOffice( question( 1, false ) ) );
        assertFalse( FormsTaskService.isOnlyDisplayedInBackOffice( new Question( ) ) );
        assertFalse( FormsTaskService.isOnlyDisplayedInBackOffice( null ) );
    }
}
